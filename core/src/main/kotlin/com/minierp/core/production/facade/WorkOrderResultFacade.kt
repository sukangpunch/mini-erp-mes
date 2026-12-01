package com.minierp.core.production.facade

import com.minierp.core.master.service.MoldService
import com.minierp.core.master.service.ShiftService
import com.minierp.core.planning.service.ProductionOrderService
import com.minierp.core.production.domain.ResultStatus
import com.minierp.core.production.policy.ClosingCalculator
import com.minierp.core.production.policy.ResultCalculator
import com.minierp.core.production.service.CycleLogService
import com.minierp.core.production.service.ProductionResultService
import com.minierp.core.quality.service.DefectRecordService
import com.minierp.core.stock.service.StockService
import com.minierp.core.workorder.domain.WorkOrder
import com.minierp.core.workorder.domain.WorkOrderStatus
import com.minierp.core.workorder.service.WorkOrderService
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * 작업지시 하나의 실적을 다시 계산하고, 끝난 것은 마감해 재고에 넣는다. 작업지시 하나가 한 트랜잭션이다.
 * ProductionResultFacade 안의 메서드로 두면 @Transactional 이 걸리지 않아 클래스를 나눴다.
 */
@Component
class WorkOrderResultFacade(
    private val workOrderService: WorkOrderService,
    private val cycleLogService: CycleLogService,
    private val productionResultService: ProductionResultService,
    private val defectRecordService: DefectRecordService,
    private val productionOrderService: ProductionOrderService,
    private val moldService: MoldService,
    private val shiftService: ShiftService,
    private val stockService: StockService,
) {

    /** 실적, 상태, 재고 이동, 현재고, 예약이 함께 커밋되거나 함께 되돌아간다. 없는 작업지시면 업무 예외를 던진다. */
    @Transactional
    fun recalculate(
        workOrderId: Long,
        now: LocalDateTime,
    ) {
        // 같은 작업지시를 두 곳에서 동시에 다시 계산하지 못하게 먼저 잠근다. 뒤에 온 쪽은 기다렸다가 고친 뒤의 상태에서 센다
        val workOrder = workOrderService.lock(workOrderId)
        // 끝난 작업지시에 늦게 온 기록을 재고와 맞추는 것은 정정의 일이다(RES-08). 취소된 작업지시의 기록은 재고에 넣지 않는다
        when (workOrder.status) {
            WorkOrderStatus.RELEASED, WorkOrderStatus.RUNNING -> Unit
            WorkOrderStatus.CLOSED, WorkOrderStatus.CANCELLED -> return
        }

        // 실적은 받을 때마다 더하지 않고 사이클 기록과 불량 기록에서 다시 계산한다
        val results = ResultCalculator.calculate(
            cycles = cycleLogService.countByShift(workOrderId, workOrder.workDate),
            defects = defectRecordService.findDefectQtyByShift(workOrderId, workOrder.workDate),
            cavityCount = moldService.findCavityCount(workOrder.moldId),
        )
        if (results.isNotEmpty()) {
            productionResultService.save(workOrderId, results)

            // 첫 사이클이 세어지면 작업지시는 도는 중, 그 생산오더는 진행 중이 된다
            if (workOrder.status == WorkOrderStatus.RELEASED) {
                workOrderService.markRunning(workOrderId)
                productionOrderService.markInProgress(workOrder.productionOrderId)
            }
        }
        closeEnded(workOrder, now)
    }

    // 끝난 교대와 끝난 작업지시의 실적을 마감해 양품을 재고에 넣는다. 사이클이 없어도 작업일이 지났으면 작업지시를 끝낸다
    private fun closeEnded(
        workOrder: WorkOrder,
        now: LocalDateTime,
    ) {
        val savedResults = productionResultService.findByWorkOrderId(workOrder.workOrderId)
        val isFinished = ClosingCalculator.isWorkOrderFinished(savedResults.sumOf { it.producedQty }, workOrder.plannedQty, workOrder.workDate, now)
        val endedShiftIds = if (isFinished) emptySet() else ClosingCalculator.endedShiftIds(shiftService.findAll(), workOrder.workDate, now)
        val resultsToClose = savedResults.filter { it.status == ResultStatus.OPEN && (isFinished || it.shiftId in endedShiftIds) }
        if (resultsToClose.isEmpty() && !isFinished) return

        // 같은 생산오더의 다른 작업지시가 그 수주 줄의 예약을 동시에 잡지 못하게 잠근다
        val productionOrder = productionOrderService.lock(workOrder.productionOrderId)
        resultsToClose.forEach {
            // 다른 쪽이 먼저 마감했으면 재고에 이미 들어갔다
            val isClosedNow = productionResultService.close(workOrder.workOrderId, it.shiftId, now)
            if (isClosedNow && it.goodQty > 0) {
                stockService.receiveProduction(
                    itemId = productionOrder.itemId,
                    goodQty = it.goodQty,
                    workOrderId = workOrder.workOrderId,
                    salesOrderLineId = productionOrder.salesOrderLineId,
                    requiredQty = productionOrder.requiredQty,
                    receivedAt = now,
                )
            }
        }
        if (!isFinished) return

        workOrderService.close(workOrder.workOrderId)
        // 작업지시가 모두 끝났고 양품이 필요한 만큼이면 생산오더가 끝난다. 모자라면 진행 중으로 남는다(RES-09, RES-10)
        val isAllClosed = workOrderService.countOpen(productionOrder.productionOrderId) == 0L
        if (isAllClosed && productionResultService.sumClosedGoodQty(productionOrder.productionOrderId) >= productionOrder.requiredQty) {
            productionOrderService.complete(productionOrder.productionOrderId)
        }
    }
}
