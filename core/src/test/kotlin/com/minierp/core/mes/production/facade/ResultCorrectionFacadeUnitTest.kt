package com.minierp.core.mes.production.facade

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.erp.planning.domain.ProductionOrder
import com.minierp.core.erp.planning.domain.ProductionOrderStatus
import com.minierp.core.mes.production.dto.internal.ShiftResultDto
import com.minierp.core.mes.production.service.ProductionResultService
import com.minierp.core.erp.stock.exception.StockErrorCode.CORRECTION_EXCEEDS_STOCK
import com.minierp.core.erp.stock.exception.StockErrorCode.SEMI_STOCK_SHORT
import com.minierp.core.erp.stock.service.StockService
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import io.mockk.verifyOrder
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 저장점 안에서 하는 정정 하나(양품이 줄어든 것, 조립이 성형품을 더 쓴 것)를 서비스 없이 확인한다. 저장점으로 되돌아가는 것은 입구의 통합 테스트(ProductionResultFacadeTest)가 본다.
 * 작업지시 41 은 생산오더 12(성형품 10, 수주 줄 7, 필요 100개)의 것이다.
 */
class ResultCorrectionFacadeUnitTest {

    private val productionResultService = mockk<ProductionResultService>()
    private val stockService = mockk<StockService>()
    private val resultCorrectionFacade = ResultCorrectionFacade(productionResultService, stockService)

    @BeforeEach
    fun `서비스 호출이 늘 성공한다고 둔다`() {
        every { productionResultService.correct(any(), any()) } just runs
        every { productionResultService.sumClosedGoodQty(PRODUCTION_ORDER_ID) } returns 99
        every { stockService.matchProductionReservation(any(), any(), any(), any()) } just runs
        every { stockService.adjustProduction(any(), any(), any(), any()) } just runs
        every { stockService.adjustAssemblyConsumption(any(), any(), any(), any(), any()) } just runs
        every { productionResultService.sumClosedGoodQty(ASSEMBLY_ORDER_ID) } returns 98
    }

    @Nested
    @DisplayName("correctDecrease - 마감된 실적의 양품이 줄어든 만큼 정정한다")
    inner class CorrectDecrease {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `실적을 고치고 예약을 먼저 줄인 뒤에 재고에서 뺀다`() {
                // given: 양품이 102개에서 99개가 됐다
                val corrected = ShiftResultDto(DAY, 52, 104, 5, 99)

                // when
                resultCorrectionFacade.correctDecrease(WORK_ORDER_ID, PRODUCTION_ORDER, corrected, diffQty = -3, AT_0745)

                // then: 예약을 먼저 줄여야 재고를 뺄 때 예약이 재고보다 많은 순간이 없다
                verifyOrder {
                    productionResultService.correct(WORK_ORDER_ID, corrected)
                    stockService.matchProductionReservation(LINE_ID, SEMI_ID, 99, AT_0745)
                    stockService.adjustProduction(SEMI_ID, -3, WORK_ORDER_ID, AT_0745)
                }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `줄일 재고가 없으면 그 오류를 그대로 올린다`() {
                // given: 부르는 쪽이 받아 그 정정만 되돌린 것으로 알린다
                every { stockService.adjustProduction(SEMI_ID, -3, WORK_ORDER_ID, AT_0745) } throws BusinessException(CORRECTION_EXCEEDS_STOCK)

                // when & then
                assertThatThrownBy { resultCorrectionFacade.correctDecrease(WORK_ORDER_ID, PRODUCTION_ORDER, ShiftResultDto(DAY, 52, 104, 5, 99), -3, AT_0745) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(CORRECTION_EXCEEDS_STOCK)
            }

            @Test
            fun `늘어난 정정은 받지 않는다`() {
                // given: 늘어난 것은 실패할 일이 없어 부르는 쪽이 직접 한다
                // when & then
                assertThatThrownBy { resultCorrectionFacade.correctDecrease(WORK_ORDER_ID, PRODUCTION_ORDER, ShiftResultDto(DAY, 52, 104, 0, 104), 2, AT_0745) }
                    .isInstanceOf(IllegalArgumentException::class.java)
            }
        }
    }

    @Nested
    @DisplayName("correctAssembly - 마감된 조립 실적이 성형품을 더 쓴 정정을 한다")
    inner class CorrectAssembly {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `더 쓴 성형품을 빼고 늘어난 완제품을 넣은 뒤에 예약을 맞춘다`() {
                // given: 늦게 온 조립 사이클 하나로 만든 수량이 99개에서 100개, 양품이 97개에서 98개가 됐다(ASM-04-1)
                val corrected = ShiftResultDto(DAY, 100, 100, 2, 98)

                // when
                resultCorrectionFacade.correctAssembly(WORK_ORDER_ID, ASSEMBLY_ORDER, corrected, goodDiffQty = 1, SEMI_ID, semiQty = 1, AT_0745)

                // then: 늘어난 것은 넣은 뒤에 예약해야 예약이 재고보다 많은 순간이 없다
                verifyOrder {
                    productionResultService.correct(WORK_ORDER_ID, corrected)
                    stockService.adjustAssemblyConsumption(LINE_ID, SEMI_ID, 1, WORK_ORDER_ID, AT_0745)
                    stockService.adjustProduction(FINISHED_ID, 1, WORK_ORDER_ID, AT_0745)
                    stockService.matchProductionReservation(LINE_ID, FINISHED_ID, 98, AT_0745)
                }
            }

            @Test
            fun `양품이 줄었으면 성형품을 뺀 뒤에 예약을 먼저 줄이고 완제품을 뺀다`() {
                // given: 늦게 온 사이클 하나와 불량 둘로 만든 수량은 하나 늘고 양품은 하나 줄었다
                val corrected = ShiftResultDto(DAY, 100, 100, 4, 96)

                // when
                resultCorrectionFacade.correctAssembly(WORK_ORDER_ID, ASSEMBLY_ORDER, corrected, goodDiffQty = -1, SEMI_ID, semiQty = 1, AT_0745)

                // then
                verifyOrder {
                    stockService.adjustAssemblyConsumption(LINE_ID, SEMI_ID, 1, WORK_ORDER_ID, AT_0745)
                    stockService.matchProductionReservation(LINE_ID, FINISHED_ID, 98, AT_0745)
                    stockService.adjustProduction(FINISHED_ID, -1, WORK_ORDER_ID, AT_0745)
                }
            }

            @Test
            fun `양품이 그대로면 완제품은 건드리지 않는다`() {
                // given: 늦게 온 사이클 하나와 불량 하나
                val corrected = ShiftResultDto(DAY, 100, 100, 3, 97)

                // when
                resultCorrectionFacade.correctAssembly(WORK_ORDER_ID, ASSEMBLY_ORDER, corrected, goodDiffQty = 0, SEMI_ID, semiQty = 1, AT_0745)

                // then
                verify(exactly = 1) { stockService.adjustAssemblyConsumption(LINE_ID, SEMI_ID, 1, WORK_ORDER_ID, AT_0745) }
                verify(exactly = 0) { stockService.adjustProduction(any(), any(), any(), any()) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `더 쓸 성형품이 장부에 없으면 그 오류를 그대로 올린다`() {
                // given: 부르는 쪽이 받아 그 정정만 되돌리고 기다린다는 것을 알린다
                every { stockService.adjustAssemblyConsumption(LINE_ID, SEMI_ID, 1, WORK_ORDER_ID, AT_0745) } throws BusinessException(SEMI_STOCK_SHORT)

                // when & then
                assertThatThrownBy {
                    resultCorrectionFacade.correctAssembly(WORK_ORDER_ID, ASSEMBLY_ORDER, ShiftResultDto(DAY, 100, 100, 2, 98), 1, SEMI_ID, 1, AT_0745)
                }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(SEMI_STOCK_SHORT)
                verify(exactly = 0) { stockService.adjustProduction(any(), any(), any(), any()) }
            }

            @Test
            fun `성형품을 더 쓰지 않은 정정은 받지 않는다`() {
                // given: 사이클 기록은 지워지지 않으므로 쓴 성형품이 줄 일이 없다
                // when & then
                assertThatThrownBy {
                    resultCorrectionFacade.correctAssembly(WORK_ORDER_ID, ASSEMBLY_ORDER, ShiftResultDto(DAY, 99, 99, 3, 96), -1, SEMI_ID, 0, AT_0745)
                }.isInstanceOf(IllegalArgumentException::class.java)
            }
        }
    }

    companion object {
        private const val WORK_ORDER_ID = 41L
        private const val PRODUCTION_ORDER_ID = 12L
        private const val SEMI_ID = 10L
        private const val LINE_ID = 7L
        private const val DAY = 1L
        private val AT_0745: LocalDateTime = LocalDateTime.of(2026, 11, 24, 7, 45)
        private val PRODUCTION_ORDER = ProductionOrder(
            PRODUCTION_ORDER_ID, "PO-20261123-000012", LINE_ID, 20, SEMI_ID, 100, 104, LocalDate.of(2026, 11, 27), ProductionOrderStatus.COMPLETED,
        )
        private const val ASSEMBLY_ORDER_ID = 11L
        private const val FINISHED_ID = 20L
        private val ASSEMBLY_ORDER = ProductionOrder(
            ASSEMBLY_ORDER_ID, "PO-20261123-000011", LINE_ID, null, FINISHED_ID, 100, 100, LocalDate.of(2026, 12, 4), ProductionOrderStatus.COMPLETED,
        )
    }
}
