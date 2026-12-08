package com.minierp.core.mes.production.facade

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.domain.Shift
import com.minierp.core.master.dto.internal.SemiComponentDto
import com.minierp.core.master.service.BomService
import com.minierp.core.master.service.MoldService
import com.minierp.core.master.service.ShiftService
import com.minierp.core.erp.planning.domain.ProductionOrder
import com.minierp.core.erp.planning.domain.ProductionOrderStatus
import com.minierp.core.erp.planning.service.ProductionOrderService
import com.minierp.core.mes.production.domain.ProductionResult
import com.minierp.core.mes.production.domain.ResultStatus
import com.minierp.core.mes.production.dto.internal.ShiftCycleCountDto
import com.minierp.core.mes.production.dto.internal.ShiftResultDto
import com.minierp.core.mes.production.service.CycleLogService
import com.minierp.core.mes.production.service.ProductionResultService
import com.minierp.core.mes.quality.dto.internal.ShiftDefectQtyDto
import com.minierp.core.mes.quality.service.DefectRecordService
import com.minierp.core.erp.stock.exception.StockErrorCode.CORRECTION_EXCEEDS_STOCK
import com.minierp.core.erp.stock.exception.StockErrorCode.SEMI_STOCK_SHORT
import com.minierp.core.erp.stock.service.StockService
import com.minierp.core.mes.workorder.domain.WorkOrder
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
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
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 작업지시 하나의 실적을 다시 계산하는 흐름을 서비스 없이 확인한다. 스프링도 DB도 띄우지 않는다.
 * 작업지시 41 은 11-24 화요일의 사출(금형 1, 2칸, 104개)이고 생산오더 12(성형품 10, 수주 줄 7, 필요 100개)의 것이다. 주간은 1번, 야간은 2번 교대다.
 * 조립의 경우는 givenAssembly 로 생산오더를 완제품의 것으로 바꿔 본다. 정말로 동작하는지는 입구의 통합 테스트(ProductionResultFacadeTest)가 본다.
 */
class WorkOrderResultFacadeUnitTest {

    private val resultCorrectionFacade = mockk<ResultCorrectionFacade>()
    private val workOrderService = mockk<WorkOrderService>()
    private val cycleLogService = mockk<CycleLogService>()
    private val productionResultService = mockk<ProductionResultService>()
    private val defectRecordService = mockk<DefectRecordService>()
    private val productionOrderService = mockk<ProductionOrderService>()
    private val moldService = mockk<MoldService>()
    private val bomService = mockk<BomService>()
    private val shiftService = mockk<ShiftService>()
    private val stockService = mockk<StockService>()
    private val workOrderResultFacade = WorkOrderResultFacade(
        resultCorrectionFacade,
        workOrderService,
        cycleLogService,
        productionResultService,
        defectRecordService,
        productionOrderService,
        moldService,
        bomService,
        shiftService,
        stockService,
    )

    @BeforeEach
    fun `설비에 내려간 작업지시 하나를 준비한다`() {
        every { workOrderService.lock(WORK_ORDER_ID) } returns workOrder(WorkOrderStatus.RELEASED)
        every { workOrderService.markRunning(any()) } just runs
        every { moldService.findCavityCount(MOLD_ID) } returns 2
        every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns emptyList()
        every { defectRecordService.findDefectQtyByShift(WORK_ORDER_ID, WORK_DATE) } returns emptyList()
        every { productionResultService.save(any(), any()) } just runs
        every { productionOrderService.markInProgress(any()) } just runs
        every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns emptyList()
        every { shiftService.findAll() } returns SHIFTS
        every { productionOrderService.lock(PRODUCTION_ORDER_ID) } returns PRODUCTION_ORDER
        every { productionResultService.close(any(), any(), any()) } returns true
        every { stockService.receiveProduction(any(), any(), any(), any()) } just runs
        every { stockService.adjustProduction(any(), any(), any(), any()) } just runs
        every { stockService.matchProductionReservation(any(), any(), any(), any()) } just runs
        every { productionResultService.correct(any(), any()) } just runs
        every { productionOrderService.reopen(any()) } just runs
        every { resultCorrectionFacade.correctDecrease(any(), any(), any(), any(), any()) } just runs
        every { resultCorrectionFacade.correctAssembly(any(), any(), any(), any(), any(), any(), any()) } just runs
        every { bomService.findSemiComponents(SEMI_ID) } returns emptyList()
        every { workOrderService.close(any()) } just runs
        every { workOrderService.countOpen(PRODUCTION_ORDER_ID) } returns 0
        every { productionResultService.sumClosedGoodQty(PRODUCTION_ORDER_ID) } returns 0
        every { productionOrderService.complete(any()) } just runs
    }

    @Nested
    @DisplayName("recalculate - 작업지시 하나의 실적을 다시 계산한다")
    inner class Recalculate {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `작업지시를 잠근 뒤에 세고, 계산한 실적을 저장한다`() {
                // given: 30번 찍었고 불량이 2개다
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 30, AT_0722))
                every { defectRecordService.findDefectQtyByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftDefectQtyDto(DAY, 2))

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0722)

                // then: 잠그기 전에 세면 같은 작업지시를 동시에 다시 계산하는 다른 쪽과 엇갈린다
                verifyOrder {
                    workOrderService.lock(WORK_ORDER_ID)
                    cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE)
                    productionResultService.save(WORK_ORDER_ID, listOf(ShiftResultDto(DAY, 30, 60, 2, 58)))
                }
            }

            @Test
            fun `설비에 내려간 작업지시에 사이클이 세어지면 도는 중으로, 그 생산오더를 진행 중으로 바꾼다`() {
                // given
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 1, AT_0722))

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0722)

                // then
                verify { workOrderService.markRunning(WORK_ORDER_ID) }
                verify { productionOrderService.markInProgress(PRODUCTION_ORDER_ID) }
            }

            @Test
            fun `이미 도는 중인 작업지시는 상태를 다시 바꾸지 않는다`() {
                // given
                every { workOrderService.lock(WORK_ORDER_ID) } returns workOrder(WorkOrderStatus.RUNNING)
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 40, AT_0722))

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0722)

                // then: 실적은 고치고 상태는 그대로 둔다
                verify { productionResultService.save(WORK_ORDER_ID, listOf(ShiftResultDto(DAY, 40, 80, 0, 80))) }
                verify(exactly = 0) { workOrderService.markRunning(any()) }
                verify(exactly = 0) { productionOrderService.markInProgress(any()) }
            }

            @Test
            fun `사이클이 없으면 실적도 상태도 건드리지 않는다`() {
                // given: 불량 기록만 먼저 들어왔다
                every { defectRecordService.findDefectQtyByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftDefectQtyDto(DAY, 2))

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0722)

                // then
                verify(exactly = 0) { productionResultService.save(any(), any()) }
                verify(exactly = 0) { workOrderService.markRunning(any()) }
                verify(exactly = 0) { productionOrderService.markInProgress(any()) }
            }

            @Test
            fun `지시한 수량을 다 만들면 열린 실적을 마감해 양품을 재고에 넣고 작업지시를 끝낸다`() {
                // given: 104개를 다 찍었고 양품이 102개다
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 52, AT_0722))
                every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns listOf(result(DAY, producedQty = 104, goodQty = 102))

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0740)

                // then: 예약을 잡기 전에 생산오더를 잠근다
                verifyOrder {
                    productionOrderService.lock(PRODUCTION_ORDER_ID)
                    productionResultService.close(WORK_ORDER_ID, DAY, AT_0740)
                    stockService.receiveProduction(SEMI_ID, 102, WORK_ORDER_ID, AT_0740)
                    workOrderService.close(WORK_ORDER_ID)
                }
            }

            @Test
            fun `작업지시가 끝나지 않았어도 교대가 끝났으면 그 교대의 실적만 마감한다`() {
                // given: 18시가 지났다. 주간은 끝났고 야간은 열려 있다
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 20, AT_0722), ShiftCycleCountDto(NIGHT, 5, AT_1830))
                every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns
                    listOf(result(DAY, producedQty = 40, goodQty = 40), result(NIGHT, producedQty = 10, goodQty = 10))

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_1830)

                // then
                verify(exactly = 1) { productionResultService.close(WORK_ORDER_ID, DAY, AT_1830) }
                verify(exactly = 0) { productionResultService.close(WORK_ORDER_ID, NIGHT, any()) }
                verify(exactly = 1) { stockService.receiveProduction(SEMI_ID, 40, WORK_ORDER_ID, AT_1830) }
                verify(exactly = 0) { workOrderService.close(any()) }
            }

            @Test
            fun `이미 마감된 실적은 다시 마감하지 않아 재고에 두 번 넣지 않는다`() {
                // given: 주간은 앞선 계산에서 마감됐다
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns
                    listOf(ShiftCycleCountDto(DAY, 20, AT_0722), ShiftCycleCountDto(NIGHT, 32, AT_1830))
                every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns
                    listOf(result(DAY, producedQty = 40, goodQty = 40, ResultStatus.CLOSED), result(NIGHT, producedQty = 64, goodQty = 64))

                // when: 다 찍었다
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_1830)

                // then
                verify(exactly = 0) { productionResultService.close(WORK_ORDER_ID, DAY, any()) }
                verify(exactly = 1) { stockService.receiveProduction(SEMI_ID, 64, WORK_ORDER_ID, AT_1830) }
            }

            @Test
            fun `다른 쪽이 먼저 마감했으면 재고에 넣지 않는다`() {
                // given: 읽을 때는 열려 있었지만 마감하려 하니 이미 마감돼 있다
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 52, AT_0722))
                every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns listOf(result(DAY, producedQty = 104, goodQty = 102))
                every { productionResultService.close(WORK_ORDER_ID, DAY, AT_0740) } returns false

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0740)

                // then
                verify(exactly = 0) { stockService.receiveProduction(any(), any(), any(), any()) }
            }

            @Test
            fun `양품이 없는 실적은 마감만 하고 재고에 넣지 않는다`() {
                // given: 4개를 찍었는데 모두 불량이고 18시가 지났다
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 2, AT_0722))
                every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns listOf(result(DAY, producedQty = 4, goodQty = 0))

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_1830)

                // then
                verify(exactly = 1) { productionResultService.close(WORK_ORDER_ID, DAY, AT_1830) }
                verify(exactly = 0) { stockService.receiveProduction(any(), any(), any(), any()) }
            }

            @Test
            fun `마감할 것이 없으면 생산오더를 잠그지 않는다`() {
                // given: 도는 중이고 교대도 끝나지 않았다
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 30, AT_0722))
                every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns listOf(result(DAY, producedQty = 60, goodQty = 58))

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0722)

                // then
                verify(exactly = 0) { productionOrderService.lock(any()) }
                verify(exactly = 0) { productionResultService.close(any(), any(), any()) }
            }

            @Test
            fun `사이클 없이 작업일이 끝나면 작업지시만 끝낸다`() {
                // given: 실적이 없다(RES-05-3)

                // when: 수요일 06시가 지났다
                workOrderResultFacade.recalculate(WORK_ORDER_ID, WEDNESDAY_0600)

                // then
                verify(exactly = 1) { workOrderService.close(WORK_ORDER_ID) }
                verify(exactly = 0) { stockService.receiveProduction(any(), any(), any(), any()) }
            }

            @Test
            fun `작업지시가 모두 끝났고 양품이 필요한 만큼이면 생산오더를 끝낸다`() {
                // given
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 52, AT_0722))
                every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns listOf(result(DAY, producedQty = 104, goodQty = 102))
                every { productionResultService.sumClosedGoodQty(PRODUCTION_ORDER_ID) } returns 102

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0740)

                // then
                verify(exactly = 1) { productionOrderService.complete(PRODUCTION_ORDER_ID) }
            }

            @Test
            fun `양품이 모자라면 생산오더를 끝내지 않는다`() {
                // given: 필요 수량 100개에 양품 98개
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 52, AT_0722))
                every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns listOf(result(DAY, producedQty = 104, goodQty = 98))
                every { productionResultService.sumClosedGoodQty(PRODUCTION_ORDER_ID) } returns 98

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0740)

                // then
                verify(exactly = 0) { productionOrderService.complete(any()) }
            }

            @Test
            fun `남은 작업지시가 있으면 양품이 넘쳐도 생산오더를 끝내지 않는다`() {
                // given
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 52, AT_0722))
                every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns listOf(result(DAY, producedQty = 104, goodQty = 102))
                every { workOrderService.countOpen(PRODUCTION_ORDER_ID) } returns 1
                every { productionResultService.sumClosedGoodQty(PRODUCTION_ORDER_ID) } returns 102

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0740)

                // then
                verify(exactly = 0) { productionOrderService.complete(any()) }
            }

            @Test
            fun `끝난 작업지시에 늦게 온 불량은 마감된 실적을 고치고 예약을 맞춘 뒤에 재고에서 뺀다`() {
                // given: 양품 102개로 마감됐는데 다시 세니 불량이 5개, 양품이 99개다(RES-08-1)
                every { workOrderService.lock(WORK_ORDER_ID) } returns workOrder(WorkOrderStatus.CLOSED)
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 52, AT_0722))
                every { defectRecordService.findDefectQtyByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftDefectQtyDto(DAY, 5))
                every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns listOf(result(DAY, producedQty = 104, goodQty = 102, ResultStatus.CLOSED))
                every { productionResultService.sumClosedGoodQty(PRODUCTION_ORDER_ID) } returns 99

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0740)

                // then: 줄어든 정정은 저장점을 두고 따로 한다. 막혀도 그것만 되돌리려는 것이다
                verifyOrder {
                    productionOrderService.lock(PRODUCTION_ORDER_ID)
                    resultCorrectionFacade.correctDecrease(WORK_ORDER_ID, PRODUCTION_ORDER, ShiftResultDto(DAY, 52, 104, 5, 99), -3, AT_0740)
                }
                verify(exactly = 0) { productionResultService.correct(any(), any()) }
                verify(exactly = 0) { stockService.adjustProduction(any(), any(), any(), any()) }
                verify(exactly = 0) { workOrderService.close(any()) }
            }

            @Test
            fun `줄어든 정정이 막혀도 나머지 마감은 진행하고 그 이유를 돌려준다`() {
                // given: 주간은 102개로 마감됐는데 다시 세니 99개다. 야간까지 104개를 다 찍었다. 줄일 재고가 다른 주문에 잡혀 있다
                every { workOrderService.lock(WORK_ORDER_ID) } returns workOrder(WorkOrderStatus.RUNNING)
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns
                    listOf(ShiftCycleCountDto(DAY, 51, AT_0722), ShiftCycleCountDto(NIGHT, 1, AT_1830))
                every { defectRecordService.findDefectQtyByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftDefectQtyDto(DAY, 3))
                every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns listOf(
                    ProductionResult(WORK_ORDER_ID, DAY, 51, 102, 0, 102, ResultStatus.CLOSED, closedAt = null),
                    ProductionResult(WORK_ORDER_ID, NIGHT, 1, 2, 0, 2, ResultStatus.OPEN, closedAt = null),
                )
                every { resultCorrectionFacade.correctDecrease(any(), any(), any(), any(), any()) } throws BusinessException(CORRECTION_EXCEEDS_STOCK)

                // when
                val blocked = workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_1830)

                // then
                assertThat(blocked).isEqualTo(CORRECTION_EXCEEDS_STOCK)
                verify(exactly = 1) { stockService.receiveProduction(SEMI_ID, 2, WORK_ORDER_ID, AT_1830) }
                verify(exactly = 1) { workOrderService.close(WORK_ORDER_ID) }
            }

            @Test
            fun `늦게 온 사이클로 양품이 늘면 재고에 먼저 더하고 예약을 맞춘다`() {
                // given: 양품 100개로 마감됐는데 다시 세니 102개다(RES-08-2)
                every { workOrderService.lock(WORK_ORDER_ID) } returns workOrder(WorkOrderStatus.CLOSED)
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 52, AT_0722))
                every { defectRecordService.findDefectQtyByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftDefectQtyDto(DAY, 2))
                every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns
                    listOf(ProductionResult(WORK_ORDER_ID, DAY, 51, 102, 2, 100, ResultStatus.CLOSED, closedAt = null))
                every { productionResultService.sumClosedGoodQty(PRODUCTION_ORDER_ID) } returns 102

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0740)

                // then
                verifyOrder {
                    stockService.adjustProduction(SEMI_ID, 2, WORK_ORDER_ID, AT_0740)
                    stockService.matchProductionReservation(LINE_ID, SEMI_ID, 100, AT_0740)
                }
            }

            @Test
            fun `끝난 작업지시에 달라진 것이 없으면 생산오더를 잠그지 않는다`() {
                // given: 마감된 숫자와 다시 센 숫자가 같다(RES-08-3)
                every { workOrderService.lock(WORK_ORDER_ID) } returns workOrder(WorkOrderStatus.CLOSED)
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 52, AT_0722))
                every { defectRecordService.findDefectQtyByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftDefectQtyDto(DAY, 2))
                every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns listOf(result(DAY, producedQty = 104, goodQty = 102, ResultStatus.CLOSED))

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0900)

                // then
                verify(exactly = 0) { productionOrderService.lock(any()) }
                verify(exactly = 0) { productionResultService.correct(any(), any()) }
            }

            @Test
            fun `정정으로 양품이 모자라게 되면 끝난 생산오더를 다시 연다`() {
                // given: 생산오더가 끝나 있었는데 양품이 97개가 됐다(RES-10-3)
                every { workOrderService.lock(WORK_ORDER_ID) } returns workOrder(WorkOrderStatus.CLOSED)
                every { productionOrderService.lock(PRODUCTION_ORDER_ID) } returns PRODUCTION_ORDER.copy(status = ProductionOrderStatus.COMPLETED)
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 52, AT_0722))
                every { defectRecordService.findDefectQtyByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftDefectQtyDto(DAY, 7))
                every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns listOf(result(DAY, producedQty = 104, goodQty = 100, ResultStatus.CLOSED))
                every { productionResultService.sumClosedGoodQty(PRODUCTION_ORDER_ID) } returns 97

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0740)

                // then
                verify(exactly = 1) { productionOrderService.reopen(PRODUCTION_ORDER_ID) }
                verify(exactly = 0) { productionOrderService.complete(any()) }
            }

            @Test
            fun `조립 실적을 마감하면 완제품을 넣은 뒤에 만든 수량만큼 성형품을 쓴다`() {
                // given: 조립 작업지시가 104번 찍었고 불량이 2개다. 장부의 성형품은 104개다(ASM-01-1)
                givenAssembly(onHandSemiQty = 104)
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 104, AT_0722))
                every { defectRecordService.findDefectQtyByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftDefectQtyDto(DAY, 2))
                every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns listOf(result(DAY, producedQty = 104, goodQty = 102))

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0740)

                // then: 불량 난 것도 성형품을 썼다(ASM-01-2)
                verifyOrder {
                    productionResultService.close(WORK_ORDER_ID, DAY, AT_0740)
                    stockService.receiveProduction(FINISHED_ID, 102, WORK_ORDER_ID, AT_0740)
                    stockService.consumeForAssembly(LINE_ID, SEMI_ID, 104, WORK_ORDER_ID, AT_0740)
                }
            }

            @Test
            fun `조립이 쓸 성형품이 장부에 모자라면 아무것도 마감하지 않고 기다린다는 것을 돌려준다`() {
                // given: 장부의 성형품이 60개뿐이다. 사출의 기록이 아직 마감되지 않았다(ASM-02-1)
                givenAssembly(onHandSemiQty = 60)
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 104, AT_0722))
                every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns listOf(result(DAY, producedQty = 104, goodQty = 104))

                // when
                val blocked = workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0740)

                // then: 열린 실적은 저장하고, 마감과 입고와 작업지시의 끝남은 모두 기다린다
                assertThat(blocked).isEqualTo(SEMI_STOCK_SHORT)
                verify(exactly = 1) { productionResultService.save(WORK_ORDER_ID, any()) }
                verify(exactly = 0) { productionResultService.close(any(), any(), any()) }
                verify(exactly = 0) { stockService.receiveProduction(any(), any(), any(), any()) }
                verify(exactly = 0) { stockService.consumeForAssembly(any(), any(), any(), any(), any()) }
                verify(exactly = 0) { workOrderService.close(any()) }
            }

            @Test
            fun `사출 실적을 마감할 때는 성형품을 쓰지 않는다`() {
                // given: 사출의 품목(성형품)에는 BOM 의 성형품이 없다
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 52, AT_0722))
                every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns listOf(result(DAY, producedQty = 104, goodQty = 104))

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0740)

                // then
                verify(exactly = 1) { stockService.receiveProduction(SEMI_ID, 104, WORK_ORDER_ID, AT_0740) }
                verify(exactly = 0) { stockService.findOnHandQty(any()) }
                verify(exactly = 0) { stockService.consumeForAssembly(any(), any(), any(), any(), any()) }
            }

            @Test
            fun `마감한 조립 실적에 늦게 온 사이클은 성형품과 함께 저장점 안에서 정정한다`() {
                // given: 103개로 마감됐는데 사이클 하나가 늦게 와 104개가 됐다(ASM-04-1)
                givenAssembly(onHandSemiQty = 1)
                every { workOrderService.lock(WORK_ORDER_ID) } returns workOrder(WorkOrderStatus.CLOSED)
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 104, AT_0722))
                every { defectRecordService.findDefectQtyByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftDefectQtyDto(DAY, 2))
                every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns
                    listOf(ProductionResult(WORK_ORDER_ID, DAY, 103, 103, 2, 101, ResultStatus.CLOSED, closedAt = null))

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0740)

                // then: 더 쓸 성형품이 없으면 막힐 수 있어 저장점 안에서 한다
                verify(exactly = 1) {
                    resultCorrectionFacade.correctAssembly(WORK_ORDER_ID, ASSEMBLY_ORDER, ShiftResultDto(DAY, 104, 104, 2, 102), 1, SEMI_ID, 1, AT_0740)
                }
                verify(exactly = 0) { stockService.adjustProduction(any(), any(), any(), any()) }
            }

            @Test
            fun `마감한 조립 실적에 늦게 온 불량은 성형품 없이 정정한다`() {
                // given: 만든 수량은 그대로이고 양품만 하나 줄었다(ASM-04-2)
                givenAssembly(onHandSemiQty = 0)
                every { workOrderService.lock(WORK_ORDER_ID) } returns workOrder(WorkOrderStatus.CLOSED)
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 104, AT_0722))
                every { defectRecordService.findDefectQtyByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftDefectQtyDto(DAY, 3))
                every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns
                    listOf(ProductionResult(WORK_ORDER_ID, DAY, 104, 104, 2, 102, ResultStatus.CLOSED, closedAt = null))

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0740)

                // then
                verify(exactly = 1) { resultCorrectionFacade.correctDecrease(WORK_ORDER_ID, ASSEMBLY_ORDER, ShiftResultDto(DAY, 104, 104, 3, 101), -1, AT_0740) }
                verify(exactly = 0) { resultCorrectionFacade.correctAssembly(any(), any(), any(), any(), any(), any(), any()) }
            }

            @Test
            fun `성형품을 더 쓰는 정정이 막히면 그 이유를 돌려준다`() {
                // given: 늦게 온 조립 사이클로 성형품을 하나 더 써야 하는데 장부에 없다
                givenAssembly(onHandSemiQty = 0)
                every { workOrderService.lock(WORK_ORDER_ID) } returns workOrder(WorkOrderStatus.CLOSED)
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 104, AT_0722))
                every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns
                    listOf(ProductionResult(WORK_ORDER_ID, DAY, 103, 103, 0, 103, ResultStatus.CLOSED, closedAt = null))
                every { resultCorrectionFacade.correctAssembly(any(), any(), any(), any(), any(), any(), any()) } throws BusinessException(SEMI_STOCK_SHORT)

                // when & then: 다음 계산에서 다시 본다
                assertThat(workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0740)).isEqualTo(SEMI_STOCK_SHORT)
            }

            @Test
            fun `성형품을 기다리는 동안에도 이미 마감된 실적의 정정은 한다`() {
                // given: 주간은 마감됐는데 늦은 불량으로 양품이 하나 줄었다. 야간은 끝났지만 쓸 성형품이 아직 장부에 없다
                givenAssembly(onHandSemiQty = 0)
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns
                    listOf(ShiftCycleCountDto(DAY, 50, AT_0722), ShiftCycleCountDto(NIGHT, 50, AT_1830))
                every { defectRecordService.findDefectQtyByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftDefectQtyDto(DAY, 1))
                every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns listOf(
                    ProductionResult(WORK_ORDER_ID, DAY, 50, 50, 0, 50, ResultStatus.CLOSED, closedAt = null),
                    ProductionResult(WORK_ORDER_ID, NIGHT, 50, 50, 0, 50, ResultStatus.OPEN, closedAt = null),
                )

                // when: 작업일이 끝났다
                val blocked = workOrderResultFacade.recalculate(WORK_ORDER_ID, WEDNESDAY_0600)

                // then: 기다리는 것은 야간의 마감뿐이다
                assertThat(blocked).isEqualTo(SEMI_STOCK_SHORT)
                verify(exactly = 1) { resultCorrectionFacade.correctDecrease(WORK_ORDER_ID, ASSEMBLY_ORDER, ShiftResultDto(DAY, 50, 50, 1, 49), -1, WEDNESDAY_0600) }
                verify(exactly = 0) { productionResultService.close(any(), any(), any()) }
                verify(exactly = 0) { workOrderService.close(any()) }
            }

            @Test
            fun `사이클 기록이 지워져 만든 수량이 줄어도 성형품은 되돌리지 않는다`() {
                // given: 104개로 마감됐는데 다시 세니 103개다. 실물은 이미 썼다
                givenAssembly(onHandSemiQty = 0)
                every { workOrderService.lock(WORK_ORDER_ID) } returns workOrder(WorkOrderStatus.CLOSED)
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 103, AT_0722))
                every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns
                    listOf(ProductionResult(WORK_ORDER_ID, DAY, 104, 104, 0, 104, ResultStatus.CLOSED, closedAt = null))

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0740)

                // then: 양품이 준 것만 정정한다
                verify(exactly = 1) { resultCorrectionFacade.correctDecrease(WORK_ORDER_ID, ASSEMBLY_ORDER, ShiftResultDto(DAY, 103, 103, 0, 103), -1, AT_0740) }
                verify(exactly = 0) { resultCorrectionFacade.correctAssembly(any(), any(), any(), any(), any(), any(), any()) }
            }

            @Test
            fun `취소된 작업지시는 세지도 재고에 넣지도 않는다`() {
                // given: 취소된 작업지시에 기록이 남아 있다
                every { workOrderService.lock(WORK_ORDER_ID) } returns workOrder(WorkOrderStatus.CANCELLED)
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 52, AT_0722))

                // when: 작업일이 지났다
                workOrderResultFacade.recalculate(WORK_ORDER_ID, WEDNESDAY_0600)

                // then
                verify(exactly = 0) { productionResultService.save(any(), any()) }
                verify(exactly = 0) { stockService.receiveProduction(any(), any(), any(), any()) }
                verify(exactly = 0) { workOrderService.close(any()) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 작업지시면 아무것도 세지 않고 그 오류를 올린다`() {
                // given
                every { workOrderService.lock(WORK_ORDER_ID) } throws BusinessException(WORK_ORDER_NOT_FOUND)

                // when & then
                assertThatThrownBy { workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0722) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(WORK_ORDER_NOT_FOUND)
                verify(exactly = 0) { cycleLogService.countByShift(any(), any()) }
            }

            @Test
            fun `BOM 에 성형품이 둘 이상이면 성형품을 빼지 않고 넘어가지 않고 멈춘다`() {
                // given: 계획이 막는 모양인데 계획 뒤에 기준정보가 바뀌었다
                givenAssembly(onHandSemiQty = 104)
                every { bomService.findSemiComponents(FINISHED_ID) } returns
                    listOf(SemiComponentDto(SEMI_ID, BigDecimal.ONE), SemiComponentDto(SEMI_ID + 1, BigDecimal.ONE))
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 104, AT_0722))
                every { productionResultService.findByWorkOrderId(WORK_ORDER_ID) } returns listOf(result(DAY, producedQty = 104, goodQty = 104))

                // when & then: 조용히 사출처럼 다루면 성형품이 빠지지 않은 채 완제품만 들어간다
                assertThatThrownBy { workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0740) }.isInstanceOf(IllegalStateException::class.java)
                verify(exactly = 0) { stockService.receiveProduction(any(), any(), any(), any()) }
            }
        }
    }

    // 완제품 F-LH(20)를 조립하는 생산오더 11 의 작업지시로 바꾼다. 받침대는 1칸이고 완제품 하나에 성형품 하나가 든다
    private fun givenAssembly(onHandSemiQty: Long) {
        every { productionOrderService.lock(PRODUCTION_ORDER_ID) } returns ASSEMBLY_ORDER
        every { moldService.findCavityCount(MOLD_ID) } returns 1
        every { bomService.findSemiComponents(FINISHED_ID) } returns listOf(SemiComponentDto(SEMI_ID, BigDecimal.ONE))
        every { stockService.findOnHandQty(SEMI_ID) } returns onHandSemiQty
        every { stockService.consumeForAssembly(any(), any(), any(), any(), any()) } just runs
    }

    private fun result(
        shiftId: Long,
        producedQty: Long,
        goodQty: Long,
        status: ResultStatus = ResultStatus.OPEN,
    ) = ProductionResult(WORK_ORDER_ID, shiftId, producedQty / 2, producedQty, producedQty - goodQty, goodQty, status, closedAt = null)

    private fun workOrder(status: WorkOrderStatus) = WorkOrder(
        workOrderId = WORK_ORDER_ID,
        workOrderNo = "WO-20261124-000041",
        productionOrderId = PRODUCTION_ORDER_ID,
        equipmentId = 3,
        moldId = MOLD_ID,
        workDate = WORK_DATE,
        seqNo = 1,
        plannedQty = 104,
        plannedStartAt = LocalDateTime.of(2026, 11, 24, 6, 0),
        plannedEndAt = LocalDateTime.of(2026, 11, 24, 7, 39),
        status = status,
    )

    companion object {
        private const val WORK_ORDER_ID = 41L
        private const val PRODUCTION_ORDER_ID = 12L
        private const val MOLD_ID = 1L
        private const val DAY = 1L
        private const val NIGHT = 2L
        private const val SEMI_ID = 10L
        private const val LINE_ID = 7L
        private val WORK_DATE: LocalDate = LocalDate.of(2026, 11, 24)
        private val AT_0722: LocalDateTime = LocalDateTime.of(2026, 11, 24, 7, 22)
        private val AT_0740: LocalDateTime = LocalDateTime.of(2026, 11, 24, 7, 40)
        private val AT_0900: LocalDateTime = LocalDateTime.of(2026, 11, 24, 9, 0)
        private val AT_1830: LocalDateTime = LocalDateTime.of(2026, 11, 24, 18, 30)
        private val WEDNESDAY_0600: LocalDateTime = LocalDateTime.of(2026, 11, 25, 6, 0)
        private val SHIFTS = listOf(Shift(DAY, "주간", "06:00", "18:00"), Shift(NIGHT, "야간", "18:00", "06:00"))
        private val PRODUCTION_ORDER = ProductionOrder(
            PRODUCTION_ORDER_ID, "PO-20261123-000012", LINE_ID, 20, SEMI_ID, 100, 104, LocalDate.of(2026, 11, 27), ProductionOrderStatus.IN_PROGRESS,
        )
        private const val FINISHED_ID = 20L
        private val ASSEMBLY_ORDER = ProductionOrder(
            PRODUCTION_ORDER_ID, "PO-20261123-000012", LINE_ID, null, FINISHED_ID, 100, 104, LocalDate.of(2026, 12, 4), ProductionOrderStatus.IN_PROGRESS,
        )
    }
}
