package com.minierp.core.mes.production.facade

import com.minierp.core.global.config.ClockConfig
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.erp.planning.domain.ProductionOrder
import com.minierp.core.erp.planning.domain.ProductionOrderStatus
import com.minierp.core.erp.planning.exception.PlanningErrorCode.PRODUCTION_ORDER_NOT_FOUND
import com.minierp.core.erp.planning.service.ProductionOrderService
import com.minierp.core.mes.production.event.ProductionRecalculatedEvent
import com.minierp.core.mes.production.service.ProductionResultService
import com.minierp.core.erp.stock.exception.StockErrorCode.CORRECTION_EXCEEDS_STOCK
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.WORK_ORDER_NOT_FOUND
import com.minierp.core.mes.workorder.service.WorkOrderService
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import io.mockk.verifyOrder
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.tuple
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.context.ApplicationEventPublisher
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 실적을 다시 계산하는 입구의 흐름을 서비스 없이 확인한다. 스프링도 DB도 띄우지 않는다.
 * 작업지시 하나를 다시 계산하는 일은 WorkOrderResultFacadeUnitTest 가 본다.
 */
class ProductionResultFacadeUnitTest {

    private val workOrderResultFacade = mockk<WorkOrderResultFacade>()
    private val workOrderService = mockk<WorkOrderService>()
    private val productionOrderService = mockk<ProductionOrderService>()
    private val productionResultService = mockk<ProductionResultService>()
    private val applicationEventPublisher = mockk<ApplicationEventPublisher>(relaxed = true)
    private val productionResultFacade = ProductionResultFacade(
        workOrderResultFacade,
        workOrderService,
        productionOrderService,
        productionResultService,
        Clock.fixed(TUESDAY_0730.atZone(ClockConfig.ZONE).toInstant(), ClockConfig.ZONE),
        applicationEventPublisher,
    )

    @Nested
    @DisplayName("recalculateActive - 진행 중인 작업지시를 모두 다시 계산한다")
    inner class RecalculateActive {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `작업일이 지금의 작업일까지인 작업지시를 읽은 순서대로 하나씩 다시 계산한다`() {
                // given: 화요일 07:30 의 작업일은 화요일이다
                every { workOrderService.findActiveIds(TUESDAY) } returns listOf(41, 42)
                every { workOrderResultFacade.recalculate(any(), any()) } returns null

                // when
                val result = productionResultFacade.recalculateActive(TUESDAY_0730)

                // then
                verifyOrder {
                    workOrderResultFacade.recalculate(41, TUESDAY_0730)
                    workOrderResultFacade.recalculate(42, TUESDAY_0730)
                }
                assertThat(result.recalculatedCount).isEqualTo(2)
                assertThat(result.failed).isEmpty()
            }

            @Test
            fun `새벽은 전날 작업일이다`() {
                // given: 수요일 03:30 은 아직 화요일 작업일이다
                every { workOrderService.findActiveIds(TUESDAY) } returns emptyList()

                // when
                productionResultFacade.recalculateActive(LocalDateTime.of(2026, 11, 25, 3, 30))

                // then: 달력의 날짜(수요일)로 읽으면 수요일 06시에 시작할 작업지시까지 본다
                verify { workOrderService.findActiveIds(TUESDAY) }
            }

            @Test
            fun `시각을 넘기지 않으면 시계의 지금으로 본다`() {
                // given: 시계는 화요일 07:30 이다
                every { workOrderService.findActiveIds(TUESDAY) } returns emptyList()

                // when
                productionResultFacade.recalculateActive()

                // then
                verify { workOrderService.findActiveIds(TUESDAY) }
            }

            @Test
            fun `다시 계산하지 못한 작업지시가 있어도 그 뒤의 작업지시를 계속한다`() {
                // given: 첫 작업지시만 실패한다
                every { workOrderService.findActiveIds(TUESDAY) } returns listOf(41, 42)
                every { workOrderResultFacade.recalculate(41, TUESDAY_0730) } throws BusinessException(WORK_ORDER_NOT_FOUND)
                every { workOrderResultFacade.recalculate(42, TUESDAY_0730) } returns null

                // when
                val result = productionResultFacade.recalculateActive(TUESDAY_0730)

                // then: 못 한 것은 이유와 함께 결과에 담는다
                assertThat(result.recalculatedCount).isEqualTo(1)
                assertThat(result.failed).extracting("workOrderId", "reason").containsExactly(tuple(41L, WORK_ORDER_NOT_FOUND))
            }

            @Test
            fun `모두 다시 센 뒤에 다시 센 시각을 알린다`() {
                // given: SCR-06-1. 다시 셀 작업지시가 없어도 화면은 설비마다의 진척을 다시 읽는다
                every { workOrderService.findActiveIds(TUESDAY) } returns emptyList()

                // when
                productionResultFacade.recalculateActive(TUESDAY_0730)

                // then
                verify { applicationEventPublisher.publishEvent(ProductionRecalculatedEvent(TUESDAY_0730)) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `정정이 막힌 작업지시는 다시 계산하지 못한 것으로 알리고 다음으로 간다`() {
                // given: 41 은 나머지는 커밋됐지만 정정이 막혔다
                every { workOrderService.findActiveIds(TUESDAY) } returns listOf(41, 42)
                every { workOrderResultFacade.recalculate(41, TUESDAY_0730) } returns CORRECTION_EXCEEDS_STOCK
                every { workOrderResultFacade.recalculate(42, TUESDAY_0730) } returns null

                // when
                val result = productionResultFacade.recalculateActive(TUESDAY_0730)

                // then
                assertThat(result.recalculatedCount).isEqualTo(1)
                assertThat(result.failed).extracting("workOrderId", "reason").containsExactly(tuple(41L, CORRECTION_EXCEEDS_STOCK))
            }

            @Test
            fun `업무 오류가 아닌 오류는 삼키지 않고 그대로 올린다`() {
                // given: DB 가 죽은 것 같은 오류. 건너뛸 일이 아니라 전체가 멈춰야 한다
                every { workOrderService.findActiveIds(TUESDAY) } returns listOf(41, 42)
                every { workOrderResultFacade.recalculate(any(), any()) } throws IllegalStateException("DB 연결이 끊겼다")

                // when & then
                assertThatThrownBy { productionResultFacade.recalculateActive(TUESDAY_0730) }.isInstanceOf(IllegalStateException::class.java)
                verify(exactly = 1) { workOrderResultFacade.recalculate(any(), any()) }
            }
        }
    }

    @Nested
    @DisplayName("recalculate - 작업지시 하나의 실적을 다시 계산한다")
    inner class Recalculate {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그 작업지시 하나를 다시 계산한다`() {
                // given: 끝난 작업지시도 받는다. 늦게 온 기록 때문에 부르는 길이다
                every { workOrderResultFacade.recalculate(41, TUESDAY_0730) } returns null

                // when
                productionResultFacade.recalculate(41)

                // then
                verify(exactly = 1) { workOrderResultFacade.recalculate(41, TUESDAY_0730) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `정정이 막혔으면 나머지는 커밋된 채로 그 이유를 업무 오류로 알린다`() {
                // given
                every { workOrderResultFacade.recalculate(41, TUESDAY_0730) } returns CORRECTION_EXCEEDS_STOCK

                // when & then
                assertThatThrownBy { productionResultFacade.recalculate(41) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(CORRECTION_EXCEEDS_STOCK)
            }
        }
    }

    @Nested
    @DisplayName("findShortageQty - 생산오더가 양품을 몇 개 모자라게 끝났는지 계산한다")
    inner class FindShortageQty {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `작업지시가 모두 끝났으면 필요 수량에서 마감된 양품을 뺀다`() {
                // given: 필요 100개에 양품 98개
                every { productionOrderService.find(12) } returns productionOrder(requiredQty = 100)
                every { workOrderService.countOpen(12) } returns 0
                every { productionResultService.sumClosedGoodQty(12) } returns 98

                // when & then
                assertThat(productionResultFacade.findShortageQty(12)).isEqualTo(2L)
            }

            @Test
            fun `남은 작업지시가 있으면 아직 모자란 것이 아니다`() {
                // given
                every { productionOrderService.find(12) } returns productionOrder(requiredQty = 10000)
                every { workOrderService.countOpen(12) } returns 2

                // when & then: 남은 작업지시가 채울 수 있다
                assertThat(productionResultFacade.findShortageQty(12)).isEqualTo(0L)
                verify(exactly = 0) { productionResultService.sumClosedGoodQty(any()) }
            }

            @Test
            fun `양품이 넘치면 0 이다`() {
                // given
                every { productionOrderService.find(12) } returns productionOrder(requiredQty = 100)
                every { workOrderService.countOpen(12) } returns 0
                every { productionResultService.sumClosedGoodQty(12) } returns 102

                // when & then
                assertThat(productionResultFacade.findShortageQty(12)).isEqualTo(0L)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 생산오더면 알린다`() {
                // given
                every { productionOrderService.find(12) } throws BusinessException(PRODUCTION_ORDER_NOT_FOUND)

                // when & then
                assertThatThrownBy { productionResultFacade.findShortageQty(12) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(PRODUCTION_ORDER_NOT_FOUND)
            }
        }
    }

    private fun productionOrder(requiredQty: Long) =
        ProductionOrder(12, "PO-20261123-000012", 7, null, 10, requiredQty, requiredQty, LocalDate.of(2026, 11, 27), ProductionOrderStatus.IN_PROGRESS)

    companion object {
        private val TUESDAY: LocalDate = LocalDate.of(2026, 11, 24)
        private val TUESDAY_0730: LocalDateTime = LocalDateTime.of(2026, 11, 24, 7, 30)
    }
}
