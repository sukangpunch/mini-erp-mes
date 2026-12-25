package com.minierp.core.mes.workorder.service

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.domain.WorkDay
import com.minierp.core.master.exception.MasterErrorCode.EQUIPMENT_NOT_FOUND
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.dto.internal.ChangeTargetDto
import com.minierp.core.mes.workorder.dto.internal.DestinationDto
import com.minierp.core.mes.workorder.dto.internal.MoveSlotDto
import com.minierp.core.mes.workorder.dto.internal.NeighborWorkDto
import com.minierp.core.mes.workorder.dto.internal.PrecedingWorkDto
import com.minierp.core.mes.workorder.dto.internal.SetupAddedDto
import com.minierp.core.mes.workorder.dto.internal.WorkOrderChangePreviewDto
import com.minierp.core.mes.workorder.dto.internal.WorkOrderPlaceDto
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.ASSEMBLY_BEFORE_MOLDING
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.CHANGE_NOT_ALLOWED
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.MOLD_BOOKED_ON_OTHER_EQUIPMENT
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.NOT_CHANGEABLE
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.NO_ROOM_IN_WORK_DAY
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.WORK_ORDER_NOT_FOUND
import com.minierp.core.mes.workorder.event.WorkOrderMovedEvent
import com.minierp.core.mes.workorder.mapper.WorkOrderChangeMapper
import com.minierp.core.mes.workorder.mapper.WorkOrderMapper
import com.minierp.core.mes.workorder.policy.MoveSlotCalculator
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime

/** 작업지시를 다른 설비나 다른 작업일로 옮기는 일(docs/domain/scenarios/work-order-change.md). */
@Service
class WorkOrderChangeService(
    private val workOrderChangeMapper: WorkOrderChangeMapper,
    private val workOrderMapper: WorkOrderMapper,

    private val applicationEventPublisher: ApplicationEventPublisher,
    private val clock: Clock,
    @Value("\${minierp.planning.setup-minutes}") private val setupMinutes: Long,
) {

    /**
     * 옮겼을 때의 자리와 영향을 계산한다. 아무것도 바꾸지 않는다. 시각은 core 가 정한다(WOC-02).
     * 실행할 때 다시 부르면 업무 오류를 실행 실패로 남겨야 하므로, 업무 오류가 부른 쪽의 트랜잭션을 되돌리게 하지 않는다(APV-03).
     */
    @Transactional(readOnly = true, noRollbackFor = [BusinessException::class])
    fun preview(
        workOrderNo: String,
        toEquipmentCode: String,
        toWorkDate: LocalDate,
    ): WorkOrderChangePreviewDto {
        val now = LocalDateTime.now(clock)
        val target = workOrderChangeMapper.findChangeTarget(workOrderNo)
            ?: throw BusinessException(WORK_ORDER_NOT_FOUND, listOf(workOrderNo))
        // 찍기 시작한 작업지시는 설비가 이미 들고 있다(WOC-01)
        if (target.status != WorkOrderStatus.RELEASED) {
            throw BusinessException(NOT_CHANGEABLE, listOf("$workOrderNo: ${target.status}"))
        }
        val destination = workOrderChangeMapper.findDestination(toEquipmentCode, target.moldId)
            ?: throw BusinessException(EQUIPMENT_NOT_FOUND, listOf(toEquipmentCode))

        checkPlace(target, destination, toWorkDate, now)
        if (target.parentProductionOrderId == null) checkAfterMolding(target, toWorkDate)

        val preceding = workOrderChangeMapper.findPrecedingWork(destination.equipmentId, toWorkDate, target.workOrderId)
        val running = workOrderChangeMapper.findRunningWork(destination.equipmentId, toWorkDate)
        val slot = slotOf(target, destination, preceding, running, toWorkDate, now)
        val to = WorkOrderPlaceDto(destination.equipmentId, destination.equipmentCode, toWorkDate, slot.startAt, slot.endAt)
        checkMoldFree(target, destination, to)
        val afterAtDestination = workOrderChangeMapper.findWorkAfter(destination.equipmentId, slot.startAt, target.workOrderId)

        return WorkOrderChangePreviewDto(
            workOrderId = target.workOrderId,
            workOrderNo = workOrderNo,
            from = WorkOrderPlaceDto(target.equipmentId, target.equipmentCode, target.workDate, target.plannedStartAt, target.plannedEndAt),
            to = to,
            needsSetup = slot.needsSetup,
            waitingAssemblies = target.parentProductionOrderId?.let { assemblyOrderId ->
                workOrderChangeMapper.findWaitingAssemblies(assemblyOrderId, nextWorkingDay(toWorkDate))
            } ?: emptyList(),
            setupAddedWorkOrders = (
                setupAddedAtOrigin(target, afterAtDestination) +
                    setupAddedAtDestination(target, destination, preceding, afterAtDestination)
                ).distinct(),
            orderNo = target.orderNo,
            lineNo = target.lineNo,
            dueDate = target.dueDate,
            dueAtRisk = finishDateOf(target, toWorkDate).isAfter(target.dueDate),
        )
    }

    // 서로 상관없는 까닭은 모아 한 번에 알린다(WOC-06, WOC-08, WOC-10)
    private fun checkPlace(
        target: ChangeTargetDto,
        destination: DestinationDto,
        toWorkDate: LocalDate,
        now: LocalDateTime,
    ) {
        val reasons = mutableListOf<String>()
        if (destination.equipmentId == target.equipmentId && toWorkDate == target.workDate) {
            reasons += "지금과 같은 설비와 작업일입니다"
        }
        if (destination.stdCycleTimeSec == null) {
            reasons += "${destination.equipmentCode} 에는 금형 ${target.moldCode} 을 올릴 수 없습니다"
        }
        if (toWorkDate.isBefore(WorkDay.dateOf(now))) {
            reasons += "$toWorkDate 은 지난 작업일입니다"
        } else if (workOrderChangeMapper.countWorkingDay(toWorkDate) == 0L) {
            reasons += "$toWorkDate 은 근무일이 아닙니다"
        }
        if (reasons.isNotEmpty()) throw BusinessException(CHANGE_NOT_ALLOWED, reasons)
    }

    // 조립은 그 사출의 다음 근무일 이후다(WOC-05)
    private fun checkAfterMolding(
        target: ChangeTargetDto,
        toWorkDate: LocalDate,
    ) {
        val lastMolding = workOrderChangeMapper.findLastMoldingWorkDate(target.productionOrderId) ?: return
        val earliest = nextWorkingDay(lastMolding)
        // 원래 날짜보다 앞으로 당길 때만 막는다. 이미 성형품을 기다리는 조립은 같은 날 다른 조립기로 옮길 수 있다
        val pullsEarlier = toWorkDate.isBefore(target.workDate)
        if (pullsEarlier && toWorkDate.isBefore(earliest)) throw BusinessException(ASSEMBLY_BEFORE_MOLDING, listOf("$earliest 부터"))
    }

    private fun slotOf(
        target: ChangeTargetDto,
        destination: DestinationDto,
        preceding: PrecedingWorkDto?,
        running: PrecedingWorkDto?,
        toWorkDate: LocalDate,
        now: LocalDateTime,
    ): MoveSlotDto {
        val slot = MoveSlotCalculator.slotOf(
            workDate = toWorkDate,
            moldId = target.moldId,
            preceding = preceding,
            running = running,
            now = now,
            plannedQty = target.plannedQty,
            cavityCount = target.cavityCount,
            cycleTimeSec = checkNotNull(destination.stdCycleTimeSec),
            setupMinutes = setupMinutes,
        )
        if (!slot.fitsInWorkDay) {
            throw BusinessException(NO_ROOM_IN_WORK_DAY, listOf("${destination.equipmentCode} $toWorkDate: ${slot.startAt} ~ ${slot.endAt}"))
        }
        return slot
    }

    // 금형 하나는 같은 시간에 한 설비에만 있다(WOC-07)
    private fun checkMoldFree(
        target: ChangeTargetDto,
        destination: DestinationDto,
        to: WorkOrderPlaceDto,
    ) {
        val overlaps = workOrderChangeMapper.countMoldOverlaps(target.moldId, destination.equipmentId, to.startAt, to.endAt, target.workOrderId)
        if (overlaps > 0) throw BusinessException(MOLD_BOOKED_ON_OTHER_EQUIPMENT, listOf("${target.moldCode}, ${to.startAt} ~ ${to.endAt}"))
    }

    // 빠진 작업과 금형이 같아 셋업 없이 계획된 뒤 작업이, 이제 금형이 다른 앞 작업 뒤에 온다(WOC-11)
    private fun setupAddedAtOrigin(
        target: ChangeTargetDto,
        afterAtDestination: NeighborWorkDto?,
    ): List<SetupAddedDto> {
        val before = workOrderChangeMapper.findWorkBefore(target.equipmentId, target.plannedStartAt, target.workOrderId)
        val after = workOrderChangeMapper.findWorkAfter(target.equipmentId, target.plannedStartAt, target.workOrderId)
            ?: return emptyList()
        // 같은 설비에서 날짜만 옮겨 여전히 그 뒤 작업의 바로 앞에 서면 앞 작업은 바뀌지 않는다
        if (after.workOrderNo == afterAtDestination?.workOrderNo) return emptyList()
        val hadNoSetup = after.moldId == target.moldId
        return if (hadNoSetup && before?.moldId != after.moldId) listOf(SetupAddedDto(after.workOrderNo, target.equipmentCode)) else emptyList()
    }

    // 앞 작업과 금형이 같아 셋업 없이 계획된 뒤 작업 앞에, 금형이 다른 작업이 끼어든다(WOC-11)
    private fun setupAddedAtDestination(
        target: ChangeTargetDto,
        destination: DestinationDto,
        preceding: PrecedingWorkDto?,
        afterAtDestination: NeighborWorkDto?,
    ): List<SetupAddedDto> {
        val after = afterAtDestination ?: return emptyList()
        val hadNoSetup = preceding?.moldId == after.moldId
        return if (hadNoSetup && target.moldId != after.moldId) listOf(SetupAddedDto(after.workOrderNo, destination.equipmentCode)) else emptyList()
    }

    // 달력이 끝나 다음 근무일을 모르면 다음 날로 본다
    private fun nextWorkingDay(workDate: LocalDate): LocalDate =
        workOrderChangeMapper.findNextWorkingDay(workDate) ?: workDate.plusDays(1)

    // 사출의 성형품은 다음 근무일부터 조립에 쓴다. 조립은 그날 끝난다
    private fun finishDateOf(
        target: ChangeTargetDto,
        toWorkDate: LocalDate,
    ): LocalDate = if (target.parentProductionOrderId != null) nextWorkingDay(toWorkDate) else toWorkDate

    /**
     * 미리보기의 자리로 옮긴다. 옮겨 간 설비의 그날 마지막 순번 다음 번호를 받는다(WOC-10).
     * 미리보기가 지금과 같은지는 부른 쪽이 먼저 본다(APV-03). 그사이 시작했으면 옮기지 않고 false 를 돌려준다(WOC-01).
     * 오류를 던지지 않는 것은 부른 쪽이 같은 트랜잭션에서 실행 실패를 남겨야 하기 때문이다.
     */
    @Transactional
    fun move(preview: WorkOrderChangePreviewDto): Boolean {
        val to = preview.to
        val seqNo = (workOrderMapper.findMaxSeqNo(to.equipmentId, to.workDate) ?: 0) + 1
        if (workOrderChangeMapper.updatePlace(preview.workOrderId, to.equipmentId, to.workDate, seqNo, to.startAt, to.endAt) == 0) return false

        applicationEventPublisher.publishEvent(WorkOrderMovedEvent(preview.workOrderId))
        return true
    }
}
