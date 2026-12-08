package com.minierp.core.erp.shipment.facade

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.erp.salesorder.dto.internal.PlannedSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.shipment.domain.Shipment
import com.minierp.core.erp.shipment.dto.internal.FailedLineDto
import com.minierp.core.erp.shipment.dto.internal.LineShipmentDto
import com.minierp.core.erp.shipment.dto.internal.ShippedLineDto
import com.minierp.core.erp.shipment.dto.internal.ShortLineDto
import com.minierp.core.erp.stock.exception.StockErrorCode.SHIPMENT_EXCEEDS_STOCK
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** 출하의 입구를 서비스 없이 확인한다. 정말로 동작하는지는 입구의 통합 테스트(ShipmentFacadeTest)가 본다. */
class ShipmentFacadeUnitTest {

    private val lineShipmentFacade = mockk<LineShipmentFacade>()
    private val salesOrderService = mockk<SalesOrderService>()
    private val clock = Clock.fixed(FRIDAY_1000.atZone(SEOUL).toInstant(), SEOUL)
    private val shipmentFacade = ShipmentFacade(lineShipmentFacade, salesOrderService, clock)

    @Nested
    @DisplayName("shipDue - 납기일이 된 수주 줄을 보낸다")
    inner class ShipDue {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `납기가 지금의 작업일까지인 줄을 하나씩 보내고 보낸 것과 모자란 것을 나눠 돌려준다`() {
                // given: 줄 셋. 하나는 보내고, 하나는 2개가 모자라고, 하나는 그사이에 다른 곳이 보냈다
                every { salesOrderService.findPlannedLinesDueBy(LocalDate.of(2026, 12, 4)) } returns listOf(LINE_1, LINE_2, LINE_3)
                every { lineShipmentFacade.ship(7, FRIDAY_1000) } returns LineShipmentDto(SHIPMENT, shortQty = 0)
                every { lineShipmentFacade.ship(8, FRIDAY_1000) } returns LineShipmentDto(shipment = null, shortQty = 2)
                every { lineShipmentFacade.ship(9, FRIDAY_1000) } returns null

                // when
                val result = shipmentFacade.shipDue()

                // then
                assertThat(result.shipped).containsExactly(ShippedLineDto(ORDER_NO, 1, "SH-20261204-000031", 100))
                assertThat(result.short).containsExactly(ShortLineDto(ORDER_NO, 2, 2))
                assertThat(result.failed).isEmpty()
            }

            @Test
            fun `새벽에 부르면 전날 작업일이 납기인 줄까지만 본다`() {
                // given: 금요일 03시는 목요일 작업일이다
                every { salesOrderService.findPlannedLinesDueBy(LocalDate.of(2026, 12, 3)) } returns emptyList()

                // when
                shipmentFacade.shipDue(LocalDateTime.of(2026, 12, 4, 3, 0))

                // then
                verify(exactly = 1) { salesOrderService.findPlannedLinesDueBy(LocalDate.of(2026, 12, 3)) }
            }

            @Test
            fun `한 줄이 업무 오류로 실패해도 다음 줄을 보낸다`() {
                // given
                every { salesOrderService.findPlannedLinesDueBy(LocalDate.of(2026, 12, 4)) } returns listOf(LINE_1, LINE_2)
                every { lineShipmentFacade.ship(7, FRIDAY_1000) } throws BusinessException(SHIPMENT_EXCEEDS_STOCK)
                every { lineShipmentFacade.ship(8, FRIDAY_1000) } returns LineShipmentDto(SHIPMENT.copy(salesOrderLineId = 8), shortQty = 0)

                // when
                val result = shipmentFacade.shipDue(FRIDAY_1000)

                // then
                assertThat(result.failed).containsExactly(FailedLineDto(ORDER_NO, 1, SHIPMENT_EXCEEDS_STOCK))
                assertThat(result.shipped).extracting("lineNo").containsExactly(2L)
            }
        }
    }

    companion object {
        private const val ORDER_NO = "SO-20261120-000001"
        private val SEOUL: ZoneId = ZoneId.of("Asia/Seoul")
        private val FRIDAY_1000: LocalDateTime = LocalDateTime.of(2026, 12, 4, 10, 0)
        private val LINE_1 = PlannedSalesOrderLineDto(7, ORDER_NO, 1)
        private val LINE_2 = PlannedSalesOrderLineDto(8, ORDER_NO, 2)
        private val LINE_3 = PlannedSalesOrderLineDto(9, ORDER_NO, 3)
        private val SHIPMENT = Shipment(31, "SH-20261204-000031", 7, 100, FRIDAY_1000)
    }
}
