package com.minierp.core.erp.shipment.facade

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.shipment.dto.internal.LineShipmentDto
import com.minierp.core.erp.shipment.fixture.ShipmentFixture
import com.minierp.core.erp.stock.fixture.StockFixture
import com.minierp.core.erp.stock.service.StockService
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
 * 같은 수주 줄을 두 곳(출하 배치가 겹쳐 돈 경우)이 동시에 보내는 경우를 실제 Oracle 에서 본다.
 * 줄마다 따로 커밋하므로 롤백으로 감싸지 않고 끝난 뒤에 지운다.
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
class LineShipmentFacadeConcurrencyTest {

    @Autowired
    lateinit var lineShipmentFacade: LineShipmentFacade

    @Autowired
    lateinit var salesOrderService: SalesOrderService

    @Autowired
    lateinit var stockService: StockService

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var stockFixture: StockFixture

    @Autowired
    lateinit var shipmentFixture: ShipmentFixture

    @AfterEach
    fun `넣은 것을 지운다`() {
        masterFixture.계획과_기준정보를_지운다()
    }

    @Nested
    @DisplayName("ship - 수주 줄 하나를 보낸다")
    inner class Ship {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `두 곳이 같은 줄을 동시에 보내도 한 번만 나가고 늦은 쪽은 모자란 것으로 착각하지 않는다`() {
                // given: 완제품 100개가 A사 몫으로 예약된 계획된 수주 줄
                val finishedId = masterFixture.완제품("F-LH")
                stockFixture.재고(finishedId, onHandQty = 100)
                val line = NewSalesOrderLineDto(finishedId, "F-LH", 100, LocalDate.of(2026, 12, 4))
                val orderNo = salesOrderService.register(NewSalesOrderDto(masterFixture.고객("A사"), null, NOW, listOf(line))).orderNo
                val lineId = stockFixture.수주_줄의_번호(orderNo)
                stockService.reserveUpTo(lineId, finishedId, 100, NOW)
                salesOrderService.markPlanned(lineId)
                val start = CountDownLatch(1)
                val pool = Executors.newFixedThreadPool(2)

                // when: 같은 순간에 보낸다
                val results = try {
                    (1..2)
                        .map {
                            pool.submit<LineShipmentDto?> {
                                start.await()
                                lineShipmentFacade.ship(lineId, NOW)
                            }
                        }
                        .also { start.countDown() }
                        .map { it.get(30, TimeUnit.SECONDS) }
                } finally {
                    pool.shutdownNow()
                    pool.awaitTermination(30, TimeUnit.SECONDS)
                }

                // then: 늦은 쪽은 줄을 잠그고 기다렸다가 이미 보낸 줄임을 본다. 줄을 잠그지 않으면 예약이 사라진 것만 보고 100개가 모자라다고 한다
                assertThat(results.filterNotNull()).hasSize(1)
                assertThat(results.filterNotNull().single().shortQty).isZero()
                assertThat(shipmentFixture.출하들()).hasSize(1)
                assertThat(stockFixture.현재고(finishedId)).isZero()
                assertThat(stockFixture.이동들()).hasSize(1)
            }
        }
    }

    companion object {
        private val NOW: LocalDateTime = LocalDateTime.of(2026, 12, 4, 10, 0)
    }
}
