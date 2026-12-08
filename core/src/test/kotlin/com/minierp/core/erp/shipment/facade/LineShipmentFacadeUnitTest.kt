package com.minierp.core.erp.shipment.facade

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.erp.salesorder.domain.OrderLineStatus
import com.minierp.core.erp.salesorder.domain.SalesOrderLine
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.shipment.domain.Shipment
import com.minierp.core.erp.shipment.dto.internal.LineShipmentDto
import com.minierp.core.erp.shipment.service.ShipmentService
import com.minierp.core.erp.stock.exception.StockErrorCode.SHIPMENT_EXCEEDS_STOCK
import com.minierp.core.erp.stock.service.StockService
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import io.mockk.verifyOrder
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 수주 줄 하나를 보내는 흐름을 서비스 없이 확인한다. 수주 줄 7 은 완제품 20 을 100개, 납기 12-04 다.
 * 정말로 동작하는지는 입구의 통합 테스트(ShipmentFacadeTest)가, 함께 되돌아가는지와 동시에 온 출하는 따로 본다.
 */
class LineShipmentFacadeUnitTest {

    private val shipmentService = mockk<ShipmentService>()
    private val salesOrderService = mockk<SalesOrderService>()
    private val stockService = mockk<StockService>()
    private val lineShipmentFacade = LineShipmentFacade(shipmentService, salesOrderService, stockService)

    @BeforeEach
    fun `계획된 수주 줄 하나를 준비한다`() {
        every { salesOrderService.lockLine(LINE_ID) } returns line(OrderLineStatus.PLANNED)
        every { stockService.lockReservedQtyOf(LINE_ID, FINISHED_ID) } returns 100
        every { shipmentService.create(LINE_ID, 100, SHIPPED_AT) } returns SHIPMENT
        every { stockService.ship(any(), any(), any(), any(), any()) } just runs
        every { salesOrderService.markShipped(LINE_ID) } just runs
    }

    @Nested
    @DisplayName("ship - 수주 줄 하나를 보낸다")
    inner class Ship {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `예약된 완제품이 주문 수량만큼이면 출하를 넣고 내보내고 납품 완료로 바꾼다`() {
                // given: @BeforeEach 에서 100개가 예약돼 있다

                // when
                val result = lineShipmentFacade.ship(LINE_ID, SHIPPED_AT)

                // then: 수주 줄을 먼저 잠가 두 곳이 동시에 보내도 한 번만 나간다
                assertThat(result).isEqualTo(LineShipmentDto(SHIPMENT, shortQty = 0))
                verifyOrder {
                    salesOrderService.lockLine(LINE_ID)
                    stockService.lockReservedQtyOf(LINE_ID, FINISHED_ID)
                    shipmentService.create(LINE_ID, 100, SHIPPED_AT)
                    stockService.ship(LINE_ID, FINISHED_ID, 100, SHIPMENT_ID, SHIPPED_AT)
                    salesOrderService.markShipped(LINE_ID)
                }
            }

            @Test
            fun `모자라면 보내지 않고 모자란 수량을 돌려준다`() {
                // given: 98개만 예약돼 있다(SHIP-02-1)
                every { stockService.lockReservedQtyOf(LINE_ID, FINISHED_ID) } returns 98

                // when
                val result = lineShipmentFacade.ship(LINE_ID, SHIPPED_AT)

                // then: 나눠 보내지 않는다
                assertThat(result).isEqualTo(LineShipmentDto(shipment = null, shortQty = 2))
                verify(exactly = 0) { shipmentService.create(any(), any(), any()) }
                verify(exactly = 0) { stockService.ship(any(), any(), any(), any(), any()) }
                verify(exactly = 0) { salesOrderService.markShipped(any()) }
            }

            @Test
            fun `잠그고 보니 이미 보낸 줄이면 아무것도 하지 않는다`() {
                // given: 목록을 읽은 뒤에 다른 곳이 먼저 보냈다
                every { salesOrderService.lockLine(LINE_ID) } returns line(OrderLineStatus.SHIPPED)

                // when
                val result = lineShipmentFacade.ship(LINE_ID, SHIPPED_AT)

                // then
                assertThat(result).isNull()
                verify(exactly = 0) { stockService.lockReservedQtyOf(any(), any()) }
                verify(exactly = 0) { shipmentService.create(any(), any(), any()) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `예약은 있는데 창고에 없으면 그 오류를 그대로 올리고 납품 완료로 바꾸지 않는다`() {
                // given: 부르는 쪽이 받아 그 줄만 실패로 알린다. 넣은 출하는 트랜잭션과 함께 되돌아간다
                every { stockService.ship(any(), any(), any(), any(), any()) } throws BusinessException(SHIPMENT_EXCEEDS_STOCK)

                // when & then
                assertThatThrownBy { lineShipmentFacade.ship(LINE_ID, SHIPPED_AT) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(SHIPMENT_EXCEEDS_STOCK)
                verify(exactly = 0) { salesOrderService.markShipped(any()) }
            }
        }
    }

    private fun line(status: OrderLineStatus) = SalesOrderLine(LINE_ID, 1, 1, FINISHED_ID, 100, LocalDate.of(2026, 12, 4), status)

    companion object {
        private const val LINE_ID = 7L
        private const val FINISHED_ID = 20L
        private const val SHIPMENT_ID = 31L
        private val SHIPPED_AT: LocalDateTime = LocalDateTime.of(2026, 12, 4, 10, 0)
        private val SHIPMENT = Shipment(SHIPMENT_ID, "SH-20261204-000031", LINE_ID, 100, SHIPPED_AT)
    }
}
