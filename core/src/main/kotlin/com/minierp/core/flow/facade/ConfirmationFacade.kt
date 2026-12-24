package com.minierp.core.flow.facade

import com.minierp.core.flow.dto.internal.ConfirmationDto
import com.minierp.core.flow.dto.internal.ConfirmationWorkOrderDto
import com.minierp.core.flow.support.PendingConfirmation
import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.dto.internal.DueJobDto
import com.minierp.core.gameclock.dto.internal.GameClockStatusDto
import com.minierp.core.gameclock.event.PlanFinishedEvent
import com.minierp.core.gameclock.exception.GameClockErrorCode.NO_CONFIRMATION_WAITING
import com.minierp.core.gameclock.service.ScheduledJobRunService
import com.minierp.core.gameclock.support.GameClock
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.stereotype.Facade
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.mes.workorder.service.WorkOrderService
import org.springframework.context.ApplicationEventPublisher

/** 05:00 계획과 06:00, 18:00 출하가 해 둔 것을 사람이 보고 확인한다(CNF-01, CNF-02). */
@Facade
class ConfirmationFacade(
    private val scheduledJobRunService: ScheduledJobRunService,
    private val workOrderService: WorkOrderService,
    private val equipmentService: EquipmentService,

    private val gameClock: GameClock,
    private val pendingConfirmation: PendingConfirmation,

    private val applicationEventPublisher: ApplicationEventPublisher,
) {

    /** 웹을 닫았다 열어도 같은 카드가 뜬다(CNF-02-2). 기다리는 일이 없으면 null 이다. */
    fun find(): ConfirmationDto? {
        val run = scheduledJobRunService.findWaiting() ?: return null
        val job = DueJobDto(run.jobType, run.dueAt)
        val detail = pendingConfirmation.find(job)
        val workOrders = if (run.jobType == JobType.PLAN) workOrdersToDispatch() else emptyList()
        return ConfirmationDto(job, run.message, detail?.plan, detail?.shipment, workOrders)
    }

    // 확인하면 거는 것과 같은 목록이다(DispatchFacade.dispatchOrderLists)
    private fun workOrdersToDispatch(): List<ConfirmationWorkOrderDto> {
        val equipmentIdToCode = equipmentService.findAll().associate { it.equipmentId to it.equipmentCode }
        return workOrderService.findUnfinished()
            .sortedWith(compareBy({ it.plannedStartAt }, { it.workOrderNo }))
            .map {
                ConfirmationWorkOrderDto(
                    it.orderNo,
                    it.lineNo,
                    checkNotNull(equipmentIdToCode[it.equipmentId]) { "작업지시의 설비가 없다: ${it.equipmentId}" },
                    it.workOrderNo,
                    it.moldCode,
                    it.itemCode,
                    it.plannedQty,
                    it.plannedStartAt,
                    it.plannedEndAt,
                )
            }
    }

    /** 끝난 것으로 적고, 계획이면 작업지시 목록을 설비로 보내게 알린 뒤 시계를 다시 켠다(CNF-02). 변경안이 붙잡고 있으면 풀릴 때 켜진다(APV-10-3). */
    fun confirm(): GameClockStatusDto {
        val run = scheduledJobRunService.findWaiting() ?: throw BusinessException(NO_CONFIRMATION_WAITING)
        // 두 곳에서 동시에 눌러도 알림과 시계 켜기는 한 번만 한다
        if (!scheduledJobRunService.confirm(run.scheduledJobRunId)) throw BusinessException(NO_CONFIRMATION_WAITING)
        pendingConfirmation.clear()

        // 끝난 것으로 적은 뒤에 알려야 거는 쪽이 이 계획을 마지막 계획으로 읽는다(PUB-02)
        if (run.jobType == JobType.PLAN) applicationEventPublisher.publishEvent(PlanFinishedEvent(run.dueAt))
        return gameClock.startWhenFree()
    }
}
