package com.minierp.core.planning.facade

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.planning.exception.PlanningErrorCode.PRODUCTION_NOT_SUPPORTED
import com.minierp.core.salesorder.dto.internal.OpenSalesOrderLineDto
import com.minierp.core.salesorder.service.SalesOrderService
import com.minierp.core.stock.service.StockService
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 수주 줄 하나를 계획하는 흐름을 서비스 없이 확인한다. 스프링도 DB도 띄우지 않는다.
 * 정말로 동작하는지는 입구의 통합 테스트(PlanningFacadeTest)가 본다.
 */
class LinePlanningFacadeUnitTest {

    private val salesOrderService = mockk<SalesOrderService>()
    private val stockService = mockk<StockService>()
    private val linePlanningFacade = LinePlanningFacade(salesOrderService, stockService)

    @Nested
    @DisplayName("plan - 수주 줄 하나를 계획한다")
    inner class Plan {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `재고를 잡으면 줄을 PLANNED 로 바꾼다`() {
                // given
                every { stockService.reserveFromStock(any(), any(), any(), any()) } returns true
                every { salesOrderService.markPlanned(any()) } just runs

                // when
                linePlanningFacade.plan(LINE, NOW)

                // then: 주문한 수량 전부를, 넘겨받은 시각으로 잡는다
                verify { stockService.reserveFromStock(salesOrderLineId = 7, itemId = 10, qty = 100, reservedAt = NOW) }
                verify { salesOrderService.markPlanned(7) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `재고를 잡지 못하면 줄을 바꾸지 않고 계획할 수 없다고 알린다`() {
                // given: 1단계는 생산을 계획하지 못한다
                every { stockService.reserveFromStock(any(), any(), any(), any()) } returns false

                // when & then
                assertThatThrownBy { linePlanningFacade.plan(LINE, NOW) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(PRODUCTION_NOT_SUPPORTED)
                verify(exactly = 0) { salesOrderService.markPlanned(any()) }
            }
        }
    }

    companion object {
        private val NOW: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
        private val LINE = OpenSalesOrderLineDto(
            salesOrderLineId = 7,
            orderNo = "SO-20261120-000001",
            lineNo = 1,
            itemId = 10,
            orderQty = 100,
            dueDate = LocalDate.of(2026, 11, 27),
        )
    }
}
