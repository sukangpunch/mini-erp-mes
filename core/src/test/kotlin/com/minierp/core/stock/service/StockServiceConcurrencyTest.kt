package com.minierp.core.stock.service

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.production.fixture.WorkOrderSeed
import com.minierp.core.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.salesorder.service.SalesOrderService
import com.minierp.core.stock.fixture.StockFixture
import org.assertj.core.api.Assertions.assertThat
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
 * 여러 수주 줄이 같은 재고를 동시에 잡으려는 경우와, 같은 새 품목이 동시에 처음 입고되는 경우를 실제 Oracle 에서 본다.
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
    @DisplayName("receiveProduction - 생산한 양품을 재고에 넣고 그 수주 줄 몫으로 필요한 만큼 예약한다")
    inner class ReceiveProduction {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `처음 들어오는 품목의 재고 줄을 다른 입고가 먼저 만들어도 실패하지 않고 그 줄에 더한다`() {
                // given: 다른 생산오더의 입고가 같은 새 품목의 재고 줄(10개)을 만들고 아직 커밋하지 않았다
                val workOrderId = workOrderSeed.사출_작업지시_둘().first.workOrderId
                val itemId = masterFixture.완제품("F-RH")
                val line = NewSalesOrderLineDto(itemId, "F-RH", 100, LocalDate.of(2026, 11, 27))
                val lineId = stockFixture.수주_줄의_번호(salesOrderService.register(NewSalesOrderDto(masterFixture.고객("B사"), null, NOW, listOf(line))).orderNo)
                val created = CountDownLatch(1)
                val release = CountDownLatch(1)
                val pool = Executors.newFixedThreadPool(2)

                val reserved = try {
                    val other = pool.submit {
                        transactionTemplate.executeWithoutResult {
                            stockFixture.재고(itemId, onHandQty = 10)
                            created.countDown()
                            release.await()
                        }
                    }
                    created.await(10, TimeUnit.SECONDS)

                    // when: 이 입고는 그 줄이 커밋될 때까지 기다리다가 키가 부딪힌다
                    val receipt = pool.submit<Long> { stockService.receiveProduction(itemId, 102, workOrderId, lineId, 100, NOW) }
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
                assertThat(reserved).isEqualTo(100)
                assertThat(stockFixture.현재고(itemId)).isEqualTo(112L)
            }
        }
    }

    companion object {
        private const val RESERVERS = 8
        private val NOW: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
    }
}
