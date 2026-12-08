package com.minierp.core.erp.salesorder.service

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.dto.internal.RegisteredSalesOrderDto
import com.minierp.core.erp.salesorder.mapper.SalesOrderMapper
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
 * 같은 주문이 동시에 여러 번 들어오는 경우를 실제 Oracle 에서 본다.
 * 요청마다 따로 커밋해야 서로를 볼 수 있으므로 롤백으로 감싸지 않고, 끝난 뒤에 넣은 것을 지운다.
 *
 * 여덟 곳이 실제로 어떤 순서로 맞물릴지는 정할 수 없다. 먼저 끝난 하나가 커밋한 뒤에 나머지가 시작하면
 * 유일 인덱스에 걸리는 길을 지나지 않고도 통과한다. 이 테스트가 보는 것은 "어떻게 맞물려도 결과가 같다"이고,
 * 유일 인덱스에 걸린 뒤 다시 읽는 길은 SalesOrderServiceUnitTest 가 늘 같은 방식으로 확인한다.
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
class SalesOrderServiceConcurrencyTest {

    @Autowired
    lateinit var salesOrderService: SalesOrderService

    @Autowired
    lateinit var salesOrderMapper: SalesOrderMapper

    @Autowired
    lateinit var masterFixture: MasterFixture

    @AfterEach
    fun `넣은 것을 지운다`() {
        masterFixture.수주와_기준정보를_지운다()
    }

    @Nested
    @DisplayName("register - 수주를 저장한다")
    inner class Register {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `같은 발주번호의 같은 주문이 동시에 여러 번 와도 수주는 한 건이고 모두 같은 수주번호를 받는다`() {
                // given
                val customerId = masterFixture.고객("A사")
                val itemId = masterFixture.완제품("F-LH")
                val order = NewSalesOrderDto(
                    customerId = customerId,
                    customerPoNo = "PO-100",
                    orderedAt = LocalDateTime.of(2026, 11, 23, 9, 0),
                    lines = listOf(NewSalesOrderLineDto(itemId, "F-LH", 2000, LocalDate.of(2026, 11, 27))),
                )
                val start = CountDownLatch(1)
                val pool = Executors.newFixedThreadPool(SENDERS)

                // when: 여덟 곳에서 같은 주문을 같은 순간에 저장한다
                val results = try {
                    (1..SENDERS)
                        .map {
                            pool.submit<RegisteredSalesOrderDto> {
                                start.await()
                                salesOrderService.register(order)
                            }
                        }
                        .also { start.countDown() }
                        .map { it.get(30, TimeUnit.SECONDS) }
                } finally {
                    // 하나가 실패해도 나머지가 모두 멈춘 뒤에 지우게 한다. 그러지 않으면 지운 뒤에 커밋되는 줄이 남는다
                    pool.shutdownNow()
                    pool.awaitTermination(30, TimeUnit.SECONDS)
                }

                // then: 하나만 새로 만들고 나머지는 이미 있는 것을 돌려받는다. 오류로 끝나는 것은 없다
                assertThat(results.count { it.created }).isEqualTo(1)
                assertThat(results.map { it.orderNo }.toSet()).hasSize(1)
                assertThat(salesOrderMapper.countSalesOrders()).isEqualTo(1)
                assertThat(salesOrderMapper.findLinesByOrderNo(results.first().orderNo)).hasSize(1)
            }
        }
    }

    companion object {
        private const val SENDERS = 8
    }
}
