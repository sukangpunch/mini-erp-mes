package com.minierp.core.production.facade

import com.minierp.core.master.service.MoldService
import com.minierp.core.planning.service.ProductionOrderService
import com.minierp.core.production.policy.ResultCalculator
import com.minierp.core.production.service.CycleLogService
import com.minierp.core.production.service.ProductionResultService
import com.minierp.core.quality.service.DefectRecordService
import com.minierp.core.workorder.domain.WorkOrderStatus
import com.minierp.core.workorder.service.WorkOrderService
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * 작업지시 하나의 실적을 다시 계산한다. 작업지시 하나가 한 트랜잭션이다.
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
) {

    /** 실적과 상태가 함께 커밋되거나 함께 되돌아간다. 없는 작업지시면 업무 예외를 던진다. */
    @Transactional
    fun recalculate(
        workOrderId: Long,
        now: LocalDateTime,
    ) {
        // 같은 작업지시를 두 곳에서 동시에 다시 계산하지 못하게 먼저 잠근다. 뒤에 온 쪽은 기다렸다가 고친 뒤의 상태에서 센다
        val workOrder = workOrderService.lock(workOrderId)

        // 실적은 받을 때마다 더하지 않고 사이클 기록과 불량 기록에서 다시 계산한다
        val results = ResultCalculator.calculate(
            cycles = cycleLogService.countByShift(workOrderId, workOrder.workDate),
            defects = defectRecordService.findDefectQtyByShift(workOrderId, workOrder.workDate),
            cavityCount = moldService.findCavityCount(workOrder.moldId),
        )
        if (results.isEmpty()) return
        productionResultService.save(workOrderId, results)

        // 첫 사이클이 세어지면 작업지시는 도는 중, 그 생산오더는 진행 중이 된다
        if (workOrder.status == WorkOrderStatus.RELEASED) {
            workOrderService.markRunning(workOrderId)
            productionOrderService.markInProgress(workOrder.productionOrderId)
        }
    }
}
