package com.minierp.core.erp.stock.service

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.production.fixture.WorkOrderSeed
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.stock.exception.StockErrorCode.SEMI_STOCK_SHORT
import com.minierp.core.erp.stock.fixture.StockFixture
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.tuple
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.transaction.support.TransactionTemplate
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * 여러 수주 줄이 같은 재고를 동시에 잡으려는 경우, 같은 새 품목이 동시에 처음 입고되는 경우,
 * 조립이 같은 성형품이나 같은 예약을 다른 쪽과 동시에 쓰는 경우를 실제 Oracle 에서 본다.
 * 예약마다 따로 커밋해야 서로를 볼 수 있으므로 롤백으로 감싸지 않고, 끝난 뒤에 넣은 것을 지운다.
 *
 * 여덟 곳이 어떤 순서로 맞물릴지는 정할 수 없다. 이 테스트가 보는 것은 "어떻게 맞물려도 재고를 넘지 않는다"이고,
 * 읽은 뒤에 재고가 줄어 다시 읽는 길은 StockServiceUnitTest 가 늘 같은 방식으로 확인한다.
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
class StockServiceConcurrencyTest {

    @Autowired
    lateinit var stockService: StockService

    @Autowired
    lateinit var salesOrderService: SalesOrderService

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var stockFixture: StockFixture

    @Autowired
    lateinit var workOrderSeed: WorkOrderSeed

    @Autowired
    lateinit var transactionTemplate: TransactionTemplate

    @AfterEach
    fun `넣은 것을 지운다`() {
        masterFixture.계획과_기준정보를_지운다()
    }

    @Nested
    @DisplayName("reserveUpTo - 창고의 재고를 있는 만큼 수주 줄 몫으로 잡는다")
    inner class ReserveUpTo {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `여러 수주 줄이 같은 재고를 동시에 잡아도 예약의 합이 재고를 넘지 않는다`() {
                // given: 재고 100개에 30개짜리 수주 줄이 여덟이다
                val itemId = masterFixture.완제품("F-LH")
                stockFixture.재고(itemId, onHandQty = 100)
                val lines = (1..RESERVERS).map { NewSalesOrderLineDto(itemId, "F-LH", 30, LocalDate.of(2026, 11, 27)) }
                val orderNo = salesOrderService.register(NewSalesOrderDto(masterFixture.고객("A사"), null, NOW, lines)).orderNo
                val lineIds = (1..RESERVERS).map { stockFixture.수주_줄의_번호(orderNo, it.toLong()) }
                val start = CountDownLatch(1)
                val pool = Executors.newFixedThreadPool(RESERVERS)

                // when: 여덟 곳에서 같은 순간에 30개씩 잡는다
                val reserved = try {
                    lineIds
                        .map { lineId ->
                            pool.submit<Long> {
                                start.await()
                                stockService.reserveUpTo(lineId, itemId, 30, NOW)
                            }
                        }
                        .also { start.countDown() }
                        .map { it.get(30, TimeUnit.SECONDS) }
                } finally {
                    // 하나가 실패해도 나머지가 모두 멈춘 뒤에 지우게 한다
                    pool.shutdownNow()
                    pool.awaitTermination(30, TimeUnit.SECONDS)
                }

                // then: 셋이 30개씩, 하나가 남은 10개를 잡고 나머지는 잡지 못한다. 오류로 끝나는 것은 없다
                assertThat(reserved.sortedDescending()).containsExactly(30L, 30L, 30L, 10L, 0L, 0L, 0L, 0L)
                // 현재고의 예약된 수와 예약의 줄이 어긋나지 않는다
                assertThat(stockFixture.예약된_수(itemId)).isEqualTo(100)
                assertThat(stockFixture.쓸_수_있는_재고(itemId)).isZero()
                assertThat(stockFixture.예약들().sumOf { it.qty }).isEqualTo(100)
                assertThat(stockFixture.예약들()).hasSize(4)
            }
        }
    }

    @Nested
    @DisplayName("receiveProduction - 생산한 양품을 재고에 넣고 생산 입고를 남긴다")
    inner class ReceiveProduction {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `처음 들어오는 품목의 재고 줄을 다른 입고가 먼저 만들어도 실패하지 않고 그 줄에 더한다`() {
                // given: 다른 생산오더의 입고가 같은 새 품목의 재고 줄(10개)을 만들고 아직 커밋하지 않았다
                val workOrderId = workOrderSeed.사출_작업지시_둘().first.workOrderId
                val itemId = masterFixture.완제품("F-RH")
                val created = CountDownLatch(1)
                val release = CountDownLatch(1)
                val pool = Executors.newFixedThreadPool(2)

                try {
                    val other = pool.submit {
                        transactionTemplate.executeWithoutResult {
                            stockFixture.재고(itemId, onHandQty = 10)
                            created.countDown()
                            release.await()
                        }
                    }
                    created.await(10, TimeUnit.SECONDS)

                    // when: 이 입고는 그 줄이 커밋될 때까지 기다리다가 키가 부딪힌다
                    val receipt = pool.submit { stockService.receiveProduction(itemId, 102, workOrderId, NOW) }
                    // 입고가 그 줄을 기다리기 시작할 틈을 둔다. 그 전에 커밋하면 부딪히지 않고 지나가 이 경우를 보지 못한다
                    Thread.sleep(500)
                    release.countDown()
                    other.get(30, TimeUnit.SECONDS)
                    receipt.get(30, TimeUnit.SECONDS)
                } finally {
                    release.countDown()
                    pool.shutdownNow()
                    pool.awaitTermination(30, TimeUnit.SECONDS)
                }

                // then: 먼저 만든 10개에 102개가 더해진다
                assertThat(stockFixture.현재고(itemId)).isEqualTo(112L)
            }
        }
    }

    @Nested
    @DisplayName("consumeForAssembly - 조립이 쓴 성형품을 빼고 그 수주 줄의 예약을 소비한다")
    inner class ConsumeForAssembly {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `두 조립이 같은 성형품을 동시에 쓰면 하나만 빠지고 다른 하나는 기다린다는 것을 알린다`() {
                // given: 성형품 100개에 60개씩 쓰려는 조립 마감 둘
                val workOrderId = workOrderSeed.사출_작업지시_둘().first.workOrderId
                val semiId = masterFixture.반제품("S-RH")
                stockFixture.재고(semiId, onHandQty = 100)
                val lineId = registerLine()
                val start = CountDownLatch(1)
                val pool = Executors.newFixedThreadPool(2)

                // when: 같은 순간에 뺀다
                val outcomes = try {
                    (1..2)
                        .map {
                            pool.submit<String> {
                                start.await()
                                try {
                                    stockService.consumeForAssembly(lineId, semiId, 60, workOrderId, NOW)
                                    "USED"
                                } catch (e: BusinessException) {
                                    e.errorCode.code
                                }
                            }
                        }
                        .also { start.countDown() }
                        .map { it.get(30, TimeUnit.SECONDS) }
                } finally {
                    pool.shutdownNow()
                    pool.awaitTermination(30, TimeUnit.SECONDS)
                }

                // then: 0 아래로 내려가지 않는다. 늦은 쪽은 DB 제약에 걸려 터지지 않고 업무 오류로 알린다
                assertThat(outcomes).containsExactlyInAnyOrder("USED", SEMI_STOCK_SHORT.code)
                assertThat(stockFixture.현재고(semiId)).isEqualTo(40L)
                assertThat(stockFixture.이동들()).extracting("movementType", "qty").containsExactly(tuple("CONSUMPTION", -60L))
            }

            @Test
            fun `조립이 예약을 쓰는 중에 사출의 정정이 같은 예약을 줄이면 기다렸다가 남은 수량에서 줄인다`() {
                // given: 수주 줄의 성형품 생산 예약 100개. 조립이 60개를 써서 그 예약을 40개로 나누고 아직 커밋하지 않았다
                val workOrderId = workOrderSeed.사출_작업지시_둘().first.workOrderId
                val semiId = masterFixture.반제품("S-RH")
                stockFixture.재고(semiId, onHandQty = 102)
                val lineId = registerLine()
                stockService.matchProductionReservation(lineId, semiId, 100, NOW)
                val used = CountDownLatch(1)
                val release = CountDownLatch(1)
                val pool = Executors.newFixedThreadPool(2)

                try {
                    val assembly = pool.submit {
                        transactionTemplate.executeWithoutResult {
                            stockService.consumeForAssembly(lineId, semiId, 60, workOrderId, NOW)
                            used.countDown()
                            release.await()
                        }
                    }
                    used.await(10, TimeUnit.SECONDS)

                    // when: 사출의 늦은 불량으로 그 수주 줄 몫을 97개로 줄인다
                    val correction = pool.submit { stockService.matchProductionReservation(lineId, semiId, 97, NOW) }
                    // 정정이 그 예약을 기다리기 시작할 틈을 둔다. 그 전에 커밋하면 엇갈리지 않고 지나가 이 경우를 보지 못한다
                    Thread.sleep(500)
                    release.countDown()
                    assembly.get(30, TimeUnit.SECONDS)
                    correction.get(30, TimeUnit.SECONDS)
                } finally {
                    release.countDown()
                    pool.shutdownNow()
                    pool.awaitTermination(30, TimeUnit.SECONDS)
                }

                // then: 쓰고 남은 40개에서 3개를 줄인다. 옛 수량 100개를 읽어 97개로 덮어쓰면 쓴 60개가 되살아난다
                assertThat(stockFixture.예약들()).extracting("qty", "status").containsExactly(tuple(37L, "ACTIVE"), tuple(60L, "CONSUMED"))
                assertThat(stockFixture.예약된_수(semiId)).isEqualTo(37L)
            }
        }
    }

    // 다른 고객의 F-RH 주문 하나를 받아 그 줄의 번호를 돌려준다. 성형품의 예약을 이 줄 몫으로 잡는다
    private fun registerLine(): Long {
        val line = NewSalesOrderLineDto(masterFixture.완제품("F-RH"), "F-RH", 100, LocalDate.of(2026, 12, 4))
        val orderNo = salesOrderService.register(NewSalesOrderDto(masterFixture.고객("B사"), null, NOW, listOf(line))).orderNo
        return stockFixture.수주_줄의_번호(orderNo)
    }

    companion object {
        private const val RESERVERS = 8
        private val NOW: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
    }
}
