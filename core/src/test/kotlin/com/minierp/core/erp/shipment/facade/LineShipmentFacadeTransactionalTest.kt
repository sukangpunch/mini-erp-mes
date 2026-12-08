package com.minierp.core.erp.shipment.facade

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.shipment.fixture.ShipmentFixture
import com.minierp.core.erp.stock.exception.StockErrorCode.SHIPMENT_EXCEEDS_STOCK
import com.minierp.core.erp.stock.fixture.StockFixture
import com.minierp.core.erp.stock.service.StockService
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 수주 줄 하나를 보내다 실패하면 넣은 출하까지 함께 되돌아가는지 실제 Oracle 에서 본다.
 * 서비스의 트랜잭션이 테스트의 트랜잭션에 묻히지 않게 롤백으로 감싸지 않고 끝난 뒤에 지운다.
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
class LineShipmentFacadeTransactionalTest {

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
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `창고에 모자라 내보내지 못하면 먼저 넣은 출하도 되돌아간다`() {
                // given: 100개가 예약돼 있는데 창고에서 10개가 사라졌다. 출하를 넣은 뒤에 재고를 빼다가 실패한다
                val finishedId = masterFixture.완제품("F-LH")
                stockFixture.재고(finishedId, onHandQty = 100)
                val line = NewSalesOrderLineDto(finishedId, "F-LH", 100, LocalDate.of(2026, 12, 4))
                val orderNo = salesOrderService.register(NewSalesOrderDto(masterFixture.고객("A사"), null, NOW, listOf(line))).orderNo
                val lineId = stockFixture.수주_줄의_번호(orderNo)
                stockService.reserveUpTo(lineId, finishedId, 100, NOW)
                salesOrderService.markPlanned(lineId)
                stockFixture.창고에서_사라졌다(finishedId, qty = 10)

                // when & then
                assertThatThrownBy { lineShipmentFacade.ship(lineId, NOW) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(SHIPMENT_EXCEEDS_STOCK)

                // then: 출하 없이 재고만 줄거나, 출하만 남는 일이 없다
                assertThat(shipmentFixture.출하들()).isEmpty()
                assertThat(stockFixture.이동들()).isEmpty()
                assertThat(stockFixture.현재고(finishedId)).isEqualTo(90L)
                assertThat(shipmentFixture.수주_줄의_상태(orderNo)).isEqualTo("PLANNED")
            }
        }
    }

    companion object {
        private val NOW: LocalDateTime = LocalDateTime.of(2026, 12, 4, 10, 0)
    }
}
