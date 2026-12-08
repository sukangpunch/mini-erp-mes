package com.minierp.core.mes.production.facade

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.exception.ErrorCode
import com.minierp.core.global.stereotype.Facade
import com.minierp.core.master.dto.internal.SemiComponentDto
import com.minierp.core.master.service.BomService
import com.minierp.core.master.service.MoldService
import com.minierp.core.master.service.ShiftService
import com.minierp.core.erp.planning.domain.ProductionOrder
import com.minierp.core.erp.planning.domain.ProductionOrderStatus
import com.minierp.core.erp.planning.service.ProductionOrderService
import com.minierp.core.mes.production.domain.ProductionResult
import com.minierp.core.mes.production.domain.ResultStatus
import com.minierp.core.mes.production.dto.internal.ShiftResultDto
import com.minierp.core.mes.production.policy.ClosingCalculator
import com.minierp.core.mes.production.policy.ResultCalculator
import com.minierp.core.mes.production.policy.SemiQtyCalculator
import com.minierp.core.mes.production.service.CycleLogService
import com.minierp.core.mes.production.service.ProductionResultService
import com.minierp.core.mes.quality.service.DefectRecordService
import com.minierp.core.erp.stock.exception.StockErrorCode.SEMI_STOCK_SHORT
import com.minierp.core.erp.stock.service.StockService
import com.minierp.core.mes.workorder.domain.WorkOrder
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.service.WorkOrderService
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * 작업지시 하나의 실적을 다시 계산하고, 끝난 것은 마감해 재고에 넣고, 마감 뒤에 달라진 것은 정정한다. 작업지시 하나가 한 트랜잭션이다.
 * 조립이면 마감할 때 쓴 성형품을 함께 뺀다(ASM-01). 조립만을 위한 경로를 따로 두지 않는다.
 * ProductionResultFacade 안의 메서드로 두면 @Transactional 이 걸리지 않아 클래스를 나눴다.
 */
@Facade
class WorkOrderResultFacade(
    private val resultCorrectionFacade: ResultCorrectionFacade,

    private val workOrderService: WorkOrderService,
    private val cycleLogService: CycleLogService,
    private val productionResultService: ProductionResultService,
    private val defectRecordService: DefectRecordService,
    private val productionOrderService: ProductionOrderService,
    private val moldService: MoldService,
    private val bomService: BomService,
    private val shiftService: ShiftService,
    private val stockService: StockService,
) {

    /**
     * 실적, 상태, 재고 이동, 현재고, 예약이 함께 커밋되거나 함께 되돌아간다. 없는 작업지시면 업무 예외를 던진다.
     * 양품이 줄어든 정정이 막히면 그 정정만 되돌리고 나머지는 커밋한 뒤 그 이유를 돌려준다. 막힌 것이 없으면 null 이다.
     * 조립이 쓴 성형품이 아직 장부에 없으면 아무것도 마감하지 않고 열린 실적과 정정만 커밋한 뒤 그 이유를 돌려준다(ASM-02).
     */
    @Transactional
    fun recalculate(
        workOrderId: Long,
        now: LocalDateTime,
    ): ErrorCode? {
        // 같은 작업지시를 두 곳에서 동시에 다시 계산하지 못하게 먼저 잠근다. 뒤에 온 쪽은 기다렸다가 고친 뒤의 상태에서 센다
        val workOrder = workOrderService.lock(workOrderId)
        // 끝난 작업지시도 늦게 온 기록을 정정하려고 센다(RES-08). 취소된 작업지시의 기록은 재고에 넣지 않는다
        when (workOrder.status) {
            WorkOrderStatus.RELEASED, WorkOrderStatus.RUNNING, WorkOrderStatus.CLOSED -> Unit
            WorkOrderStatus.CANCELLED -> return null
        }

        // 실적은 받을 때마다 더하지 않고 사이클 기록과 불량 기록에서 다시 계산한다
        val results = ResultCalculator.calculate(
            cycles = cycleLogService.countByShift(workOrderId, workOrder.workDate),
            defects = defectRecordService.findDefectQtyByShift(workOrderId, workOrder.workDate),
            cavityCount = moldService.findCavityCount(workOrder.moldId),
        )
        if (results.isNotEmpty()) {
            // 열린 줄만 고치고 새 줄을 넣는다. 마감된 줄은 아래에서 정정한다
            productionResultService.save(workOrderId, results)

            // 첫 사이클이 세어지면 작업지시는 도는 중, 그 생산오더는 진행 중이 된다
            if (workOrder.status == WorkOrderStatus.RELEASED) {
                workOrderService.markRunning(workOrderId)
                productionOrderService.markInProgress(workOrder.productionOrderId)
            }
        }
        return settle(workOrder, results, now)
    }

    // 마감된 실적의 달라진 것은 정정하고, 끝난 교대와 끝난 작업지시의 실적은 마감해 재고에 넣는다. 막힌 정정의 이유를 돌려준다
    private fun settle(
        workOrder: WorkOrder,
        results: List<ShiftResultDto>,
        now: LocalDateTime,
    ): ErrorCode? {
        val savedResults = productionResultService.findByWorkOrderId(workOrder.workOrderId)
        val shiftIdToResult = results.associateBy { it.shiftId }
        val corrections = savedResults.mapNotNull { saved ->
            shiftIdToResult[saved.shiftId]?.takeIf { saved.isClosedAndDiffersFrom(it) }?.let { saved to it }
        }
        val isFinished = workOrder.status == WorkOrderStatus.CLOSED ||
            ClosingCalculator.isWorkOrderFinished(results.sumOf { it.producedQty }, workOrder.plannedQty, workOrder.workDate, now)
        val endedShiftIds = if (isFinished) emptySet() else ClosingCalculator.endedShiftIds(shiftService.findAll(), workOrder.workDate, now)
        val resultsToClose = savedResults.filter { it.status == ResultStatus.OPEN && (isFinished || it.shiftId in endedShiftIds) }
        val isClosingWorkOrder = isFinished && workOrder.status != WorkOrderStatus.CLOSED
        if (corrections.isEmpty() && resultsToClose.isEmpty() && !isClosingWorkOrder) return null

        // 같은 생산오더의 다른 작업지시가 그 수주 줄의 예약을 동시에 맞추지 못하게 잠근다
        val productionOrder = productionOrderService.lock(workOrder.productionOrderId)
        // 조립이면 그 완제품에 BOM 의 성형품이 있다. 사출의 품목(성형품)에는 없다
        val semis = bomService.findSemiComponents(productionOrder.itemId)
        // 계획이 성형품이 하나인 BOM 만 받으므로(NO_SINGLE_SEMI_IN_BOM) 둘 이상이면 기준정보가 계획 뒤에 바뀐 것이다
        check(semis.size <= 1) { "BOM 의 성형품이 둘 이상이다: 품목 ${productionOrder.itemId}" }
        val semi = semis.firstOrNull()
        // 조립이 쓴 성형품이 아직 장부에 없으면(사출의 기록이 마감 전) 마감을 통째로 기다린다. 이미 마감된 실적의 정정은 한다(ASM-02)
        val isWaitingForSemi = semi != null && semiQtyOf(resultsToClose, semi) > stockService.findOnHandQty(semi.itemId)

        // 실패할 수 있는 정정(양품이 줄었거나 성형품을 더 써야 함)은 저장점 안에서 따로 한다
        val (guarded, others) = corrections.partition { (saved, corrected) ->
            corrected.goodQty < saved.goodQty || semiDiffQtyOf(saved, corrected, semi) > 0
        }
        others.forEach { (_, corrected) -> productionResultService.correct(workOrder.workOrderId, corrected) }
        // 다른 쪽이 먼저 마감했으면 재고에 이미 들어갔다
        val closedResults = if (isWaitingForSemi) {
            emptyList()
        } else {
            resultsToClose.filter { productionResultService.close(workOrder.workOrderId, it.shiftId, now) }
        }
        val receivedQtys = closedResults.map { it.goodQty }.filter { it > 0 }
        val increasedQtys = others.map { (saved, corrected) -> corrected.goodQty - saved.goodQty }.filter { it > 0 }

        // 예약이 재고보다 많은 순간이 없게, 늘리는 것을 먼저 하고 예약을 맞춘 뒤에 줄인다
        receivedQtys.forEach { stockService.receiveProduction(productionOrder.itemId, it, workOrder.workOrderId, now) }
        increasedQtys.forEach { stockService.adjustProduction(productionOrder.itemId, it, workOrder.workOrderId, now) }
        // 완제품이 들어오는 것과 성형품이 나가는 것은 한 묶음이다. 위에서 본 뒤에 다른 조립이 가져갔으면 여기서 막혀 전체가 되돌아간다
        val usedSemiQty = semi?.let { semiQtyOf(closedResults, it) } ?: 0
        if (semi != null && usedSemiQty > 0) {
            stockService.consumeForAssembly(productionOrder.salesOrderLineId, semi.itemId, usedSemiQty, workOrder.workOrderId, now)
        }
        // 그 수주 줄 몫으로 필요 수량과 마감된 양품 가운데 작은 쪽이 예약되어 있어야 한다(RES-07, RES-08-4)
        stockService.matchProductionReservation(
            productionOrder.salesOrderLineId,
            productionOrder.itemId,
            minOf(productionOrder.requiredQty, productionResultService.sumClosedGoodQty(productionOrder.productionOrderId)),
            now,
        )
        // 줄일 재고나 더 쓸 성형품이 없어 막힌 정정은 그것만 되돌리고 나머지 마감은 진행한다. 막힌 채로 두면 이 작업지시가 영영 끝나지 않는다
        val blocked = guarded.mapNotNull { (saved, corrected) ->
            try {
                val goodDiffQty = corrected.goodQty - saved.goodQty
                val semiDiffQty = semiDiffQtyOf(saved, corrected, semi)
                if (semi != null && semiDiffQty > 0) {
                    resultCorrectionFacade.correctAssembly(workOrder.workOrderId, productionOrder, corrected, goodDiffQty, semi.itemId, semiDiffQty, now)
                } else {
                    resultCorrectionFacade.correctDecrease(workOrder.workOrderId, productionOrder, corrected, goodDiffQty, now)
                }
                null
            } catch (e: BusinessException) {
                e.errorCode
            }
        }

        if (isClosingWorkOrder && !isWaitingForSemi) workOrderService.close(workOrder.workOrderId)
        settleProductionOrder(productionOrder, productionResultService.sumClosedGoodQty(productionOrder.productionOrderId))
        return if (isWaitingForSemi) SEMI_STOCK_SHORT else blocked.firstOrNull()
    }

    private fun semiQtyOf(
        results: List<ProductionResult>,
        semi: SemiComponentDto,
    ): Long = results.sumOf { SemiQtyCalculator.calculate(it.producedQty, semi.qtyPer) }

    // 늦게 온 조립 사이클로 더 쓴 성형품의 수. 사출이면 0 이다.
    // 사이클 기록이 지워져 만든 수량이 줄어도 성형품은 되돌리지 않는다. 실물은 이미 썼다
    private fun semiDiffQtyOf(
        saved: ProductionResult,
        corrected: ShiftResultDto,
        semi: SemiComponentDto?,
    ): Long {
        if (semi == null) return 0

        val diffQty = SemiQtyCalculator.calculate(corrected.producedQty, semi.qtyPer) - SemiQtyCalculator.calculate(saved.producedQty, semi.qtyPer)
        return diffQty.coerceAtLeast(0)
    }

    // 작업지시가 모두 끝났고 양품이 필요한 만큼이면 생산오더가 끝난다. 정정으로 모자라게 되면 다시 연다(RES-09, RES-10)
    private fun settleProductionOrder(
        productionOrder: ProductionOrder,
        closedGoodQty: Long,
    ) {
        val isAllClosed = workOrderService.countOpen(productionOrder.productionOrderId) == 0L
        if (isAllClosed && closedGoodQty >= productionOrder.requiredQty) {
            productionOrderService.complete(productionOrder.productionOrderId)
        } else if (productionOrder.status == ProductionOrderStatus.COMPLETED) {
            productionOrderService.reopen(productionOrder.productionOrderId)
        }
    }

    private fun ProductionResult.isClosedAndDiffersFrom(result: ShiftResultDto): Boolean =
        status == ResultStatus.CLOSED &&
            (cycleCount != result.cycleCount || producedQty != result.producedQty || defectQty != result.defectQty || goodQty != result.goodQty)
}
