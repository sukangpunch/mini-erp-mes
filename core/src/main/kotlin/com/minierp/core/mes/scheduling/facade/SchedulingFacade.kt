package com.minierp.core.mes.scheduling.facade

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.stereotype.Facade
import com.minierp.core.master.domain.WorkingDays
import com.minierp.core.master.dto.internal.MoldEquipmentOptionDto
import com.minierp.core.master.service.MoldService
import com.minierp.core.mes.scheduling.dto.internal.ChosenMoldEquipmentDto
import com.minierp.core.mes.scheduling.dto.internal.MoldEquipmentCandidateDto
import com.minierp.core.mes.scheduling.dto.internal.WorkOrderSlotDto
import com.minierp.core.mes.scheduling.exception.SchedulingErrorCode.NO_EQUIPMENT_FOR_MOLD
import com.minierp.core.mes.scheduling.exception.SchedulingErrorCode.NO_USABLE_MOLD
import com.minierp.core.mes.scheduling.policy.MoldEquipmentSelector
import com.minierp.core.mes.scheduling.policy.OrderQtyCalculator
import com.minierp.core.mes.scheduling.policy.WorkDaySplitter
import com.minierp.core.mes.workorder.dto.internal.NewWorkOrderDto
import com.minierp.core.mes.workorder.service.WorkOrderService
import org.springframework.beans.factory.annotation.Value
import java.time.LocalDateTime

/**
 * MES 의 일정 계획. 금형과 설비를 고르고, 지시 수량을 정하고, 작업일마다의 작업지시를 만든다.
 * 수주 줄 하나의 계획(flow 의 LinePlanningFacade)이 부른다. 트랜잭션은 부르는 쪽의 것을 따른다.
 */
@Facade
class SchedulingFacade(
    private val moldService: MoldService,
    private val workOrderService: WorkOrderService,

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
}
