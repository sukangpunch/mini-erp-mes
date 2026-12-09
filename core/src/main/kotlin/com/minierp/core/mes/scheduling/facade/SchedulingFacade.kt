package com.minierp.core.mes.scheduling.facade

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.stereotype.Facade
import com.minierp.core.master.domain.WorkDay
import com.minierp.core.master.domain.WorkingDays
import com.minierp.core.master.dto.internal.MoldEquipmentOptionDto
import com.minierp.core.master.service.MoldService
import com.minierp.core.mes.production.service.ProductionResultService
import com.minierp.core.mes.scheduling.dto.internal.ChosenMoldEquipmentDto
import com.minierp.core.mes.scheduling.dto.internal.MoldEquipmentCandidateDto
import com.minierp.core.mes.scheduling.dto.internal.ShortfallDto
import com.minierp.core.mes.scheduling.dto.internal.WorkOrderSlotDto
import com.minierp.core.mes.scheduling.exception.SchedulingErrorCode.NO_EQUIPMENT_FOR_MOLD
import com.minierp.core.mes.scheduling.exception.SchedulingErrorCode.NO_USABLE_MOLD
import com.minierp.core.mes.scheduling.policy.MoldEquipmentSelector
import com.minierp.core.mes.scheduling.policy.OrderQtyCalculator
import com.minierp.core.mes.scheduling.policy.ShortfallCalculator
import com.minierp.core.mes.scheduling.policy.WorkDaySplitter
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.dto.internal.LastWorkOrderDto
import com.minierp.core.mes.workorder.dto.internal.NewWorkOrderDto
import com.minierp.core.mes.workorder.dto.internal.QueuedWorkOrderDto
import com.minierp.core.mes.workorder.service.WorkOrderService
import org.springframework.beans.factory.annotation.Value
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * MES 의 일정 계획. 금형과 설비를 고르고, 지시 수량을 정하고, 작업일마다의 작업지시를 만든다.
 * 수주 줄 하나의 계획(flow 의 LinePlanningFacade)이 부른다. 트랜잭션은 부르는 쪽의 것을 따른다.
 */
@Facade
class SchedulingFacade(
    private val moldService: MoldService,
    private val workOrderService: WorkOrderService,
    private val productionResultService: ProductionResultService,

    @Value("\${minierp.planning.setup-minutes}") private val setupMinutes: Long,
) {

    /** 금형과 설비를 함께 고른다. 금형이 없는 것과 올릴 설비가 없는 것은 이유를 나눠 알린다. */
    fun choose(
        itemId: Long,
        planStart: LocalDateTime,
    ): ChosenMoldEquipmentDto {
        val options = moldService.findOptions(itemId)
        if (options.isEmpty()) {
            throw BusinessException(if (moldService.countAvailable(itemId) == 0L) NO_USABLE_MOLD else NO_EQUIPMENT_FOR_MOLD)
        }

        val candidateToOption = options.associateBy { candidateOf(it, planStart) }
        val selected = checkNotNull(MoldEquipmentSelector.select(candidateToOption.keys.toList()))
        return ChosenMoldEquipmentDto(candidateToOption.getValue(selected), selected.startAt, selected.needsSetup)
    }

    private fun candidateOf(
        option: MoldEquipmentOptionDto,
        planStart: LocalDateTime,
    ): MoldEquipmentCandidateDto {
        val lastOnEquipment = workOrderService.findLastOnEquipment(option.equipmentId)
        val moldFreeAt = workOrderService.findMoldFreeAt(option.moldId)
        // 금형의 마지막 작업이 이 설비의 마지막 작업이면 금형이 이미 올라가 있어 셋업이 없다
        val isMoldMounted = lastOnEquipment != null && lastOnEquipment.moldId == option.moldId && lastOnEquipment.plannedEndAt == moldFreeAt

        return MoldEquipmentCandidateDto(
            moldCode = option.moldCode,
            equipmentCode = option.equipmentCode,
            startAt = MoldEquipmentSelector.earliestStart(planStart, lastOnEquipment?.plannedEndAt, moldFreeAt),
            needsSetup = !isMoldMounted,
            expectedYield = option.expectedYield,
            cycleTimeSec = option.stdCycleTimeSec,
        )
    }

    // 지시 수량 = 필요 수량 ÷ 금형의 예상 수율
    fun plannedQtyOf(
        requiredQty: Long,
        chosen: ChosenMoldEquipmentDto,
    ): Long = OrderQtyCalculator.calculate(requiredQty, chosen.option.expectedYield, chosen.option.cavityCount)

    /** 지시 수량을 작업일마다의 작업지시로 나눠 만들고, 나눈 자리를 돌려준다. */
    fun createWorkOrders(
        productionOrderId: Long,
        chosen: ChosenMoldEquipmentDto,
        startAt: LocalDateTime,
        plannedQty: Long,
        workingDays: WorkingDays,
    ): List<WorkOrderSlotDto> {
        val option = chosen.option
        val slots = WorkDaySplitter.split(startAt, plannedQty, option.cavityCount, option.stdCycleTimeSec, chosen.needsSetup, setupMinutes, workingDays)

        workOrderService.create(
            slots.map { NewWorkOrderDto(productionOrderId, option.equipmentId, option.moldId, it.workDate, it.startAt, it.endAt, it.qty) },
        )
        return slots
    }

    /**
     * 05:00 계획이 이어 붙일 생산오더. 다음 작업일 이후에 작업지시가 없는데 양품이 모자란 것이다.
     * 지금 도는 작업지시가 작업일이 끝날 때까지 최대 속도로 더 찍을 양은 모자란 것에서 뺀다. 끝나는 시각의 순서다.
     */
    fun findShortfalls(now: LocalDateTime): List<ShortfallDto> {
        val currentWorkDate = WorkDay.dateOf(now)

        return workOrderService.findLastOfUnfinishedProductionOrders(currentWorkDate.plusDays(1)).mapNotNull { last ->
            val appendQty = ShortfallCalculator.appendQty(
                requiredQty = last.requiredQty,
                goodQty = productionResultService.sumGoodQty(last.productionOrderId),
                expectedQty = expectedQtyOf(last, currentWorkDate, now),
                expectedYield = last.expectedYield,
                cavityCount = last.cavityCount,
            )
            if (appendQty == 0L) {
                null
            } else {
                ShortfallDto(last.productionOrderId, last.orderNo, last.lineNo, last.equipmentId, last.moldId, last.cavityCount, last.stdCycleTimeSec, appendQty)
            }
        }
    }

    // 지금의 작업일에 아직 끝나지 않은 작업지시만 더 찍는다. 지난 작업일의 것은 마감을 기다릴 뿐이다
    private fun expectedQtyOf(
        last: LastWorkOrderDto,
        currentWorkDate: LocalDate,
        now: LocalDateTime,
    ): Long {
        val isOpen = when (last.status) {
            WorkOrderStatus.RELEASED, WorkOrderStatus.RUNNING -> true
            WorkOrderStatus.CLOSED, WorkOrderStatus.CANCELLED -> false
        }
        if (!isOpen || last.workDate != currentWorkDate) return 0

        val producedQty = productionResultService.findByWorkOrderId(last.workOrderId).sumOf { it.producedQty }
        return ShortfallCalculator.expectedQty(
            remainingQty = last.plannedQty - producedQty,
            from = maxOf(now, last.plannedStartAt),
            until = WorkDay.endOf(currentWorkDate),
            cavityCount = last.cavityCount,
            cycleTimeSec = last.stdCycleTimeSec,
        )
    }

    /**
     * 모자란 것을 같은 설비와 금형으로 planStart 의 맨 앞에 붙인다. 그 설비에 그 작업일부터 잡혀 있던 작업지시는 취소하고
     * 붙인 것 뒤에 같은 순서로 새 번호로 다시 나눠 잡는다. 금형이 다른 설비와 겹치면 업무 예외를 던지고, 부른 쪽이 되돌린다.
     */
    fun appendShortfall(
        shortfall: ShortfallDto,
        planStart: LocalDateTime,
        workingDays: WorkingDays,
    ) {
        val workDate = WorkDay.dateOf(planStart)
        val queued = workOrderService.findQueuedFrom(shortfall.equipmentId, workDate)
        workOrderService.cancelQueuedFrom(shortfall.equipmentId, workDate)

        val appended = QueuedWorkOrderDto(shortfall.productionOrderId, shortfall.moldId, shortfall.appendQty, planStart, shortfall.cavityCount, shortfall.stdCycleTimeSec)
        // 취소한 뒤의 마지막 작업은 전날 작업일의 것이다. 그 금형이 올라가 있다
        var mountedMoldId = workOrderService.findLastOnEquipment(shortfall.equipmentId)?.moldId
        var freeAt = planStart
        val newWorkOrders = (listOf(appended) + joinRuns(queued)).flatMap { run ->
            // 원래 시작보다 앞당기지 않는다. 금형이 비기를 기다리거나 사출 다음 날을 기다린 작업이 있다
            val slots = WorkDaySplitter.split(
                maxOf(freeAt, run.plannedStartAt), run.plannedQty, run.cavityCount, run.stdCycleTimeSec,
                needsSetup = run.moldId != mountedMoldId, setupMinutes, workingDays,
            )
            mountedMoldId = run.moldId
            freeAt = slots.last().endAt
            slots.map { NewWorkOrderDto(run.productionOrderId, shortfall.equipmentId, run.moldId, it.workDate, it.startAt, it.endAt, it.qty) }
        }
        workOrderService.create(newWorkOrders)
    }

    // 한 생산오더의 며칠짜리 작업지시는 이어진 하나의 작업이다. 하나로 합쳐 다시 나눠야 작업일마다 작업지시가 하나다
    private fun joinRuns(queued: List<QueuedWorkOrderDto>): List<QueuedWorkOrderDto> =
        queued.fold(mutableListOf()) { runs, workOrder ->
            val previous = runs.lastOrNull()
            if (previous != null && previous.productionOrderId == workOrder.productionOrderId && previous.moldId == workOrder.moldId) {
                runs[runs.lastIndex] = previous.copy(plannedQty = previous.plannedQty + workOrder.plannedQty)
            } else {
                runs += workOrder
            }
            runs
        }
}
