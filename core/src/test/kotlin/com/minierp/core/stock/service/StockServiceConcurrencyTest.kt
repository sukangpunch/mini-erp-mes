package com.minierp.core.stock.service

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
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
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * 여러 수주 줄이 같은 재고를 동시에 잡으려는 경우를 실제 Oracle 에서 본다.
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

    companion object {
        private const val RESERVERS = 8
        private val NOW: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
    }
}
