package com.minierp.core.mes.dispatch.facade

import com.minierp.core.mes.dispatch.infrastructure.MqttRetainedPublisher
import com.minierp.core.mes.dispatch.policy.DispatchMessageCalculator
import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.service.GameClockChangeService
import com.minierp.core.gameclock.service.ScheduledJobRunService
import com.minierp.core.global.stereotype.Facade
import com.minierp.core.master.domain.WorkDay
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.master.service.WorkCalendarService
import com.minierp.core.mes.workorder.service.WorkOrderService
import tools.jackson.databind.json.JsonMapper

/**
 * 설비에 게임 시계와 작업지시 목록을 건다. 무엇을 걸지는 늘 그 순간의 DB 에서 읽는다(PUB-05).
 * 처음 거는 것과 다시 붙어 다시 거는 것이 같은 길로 돈다. 걸지 못하면 false 를 돌려주고, 다시 거는 것은 부른 쪽(DispatchWorker)이 맡는다.
 */
@Facade
class DispatchFacade(
    private val gameClockChangeService: GameClockChangeService,
    private val scheduledJobRunService: ScheduledJobRunService,
    private val equipmentService: EquipmentService,
    private val workCalendarService: WorkCalendarService,
    private val workOrderService: WorkOrderService,

    private val mqttRetainedPublisher: MqttRetainedPublisher,

    private val jsonMapper: JsonMapper,
) {

    /** 저장한 마지막 시계를 건다. 시계가 아직 시작하지 않았으면 걸 것이 없다(PUB-01). */
    fun dispatchClock(): Boolean {
        val change = gameClockChangeService.findLatest() ?: return true
        return mqttRetainedPublisher.publish(CLOCK_TOPIC, jsonMapper.writeValueAsBytes(DispatchMessageCalculator.clockMessage(change)))
    }

    /** 마지막으로 끝난 계획의 시각으로 설비마다 목록을 건다. 계획이 한 번도 끝나지 않았으면 걸 것이 없다(PUB-02, PUB-03, PUB-05-2). */
    fun dispatchOrderLists(): Boolean {
        // 확인을 기다리는 계획의 작업지시는 확인한 뒤에 건다. 확인하면 계획이 끝났다는 알림으로 다시 불린다(CNF-02-1)
        if (scheduledJobRunService.findWaiting()?.jobType == JobType.PLAN) return true
        // 늦게 걸어도 발행 시각은 계획의 시각이다. 브로커가 늦게 살아나도 설비가 같은 기록을 찍는다(PUB-03, 2026-12-04에 사용자가 정함)
        val planAt = scheduledJobRunService.findJobTypeToLastDoneAt()[JobType.PLAN] ?: return true
        // 다음 계획은 그 작업일의 다음 근무일 06시부터 만든다(LinePlanningFacade). 같은 규칙으로 세야 계획과 서로를 기다리지 않는다
        val nextPlanWorkDate = WorkDay.dateOf(planAt.plusDays(1))
        val nextWorkingDay = workCalendarService.findWorkingDaysAfter(nextPlanWorkDate).nextAfter(nextPlanWorkDate)
        val validUntil = DispatchMessageCalculator.validUntil(nextPlanWorkDate, nextWorkingDay)
        val orderLists = DispatchMessageCalculator.orderLists(equipmentService.findAll(), workOrderService.findUnfinished(), planAt, validUntil)

        // 한 설비에 걸지 못해도 나머지는 건다. 하나라도 못 걸었으면 다음에 전부 다시 건다
        return orderLists
            .map { mqttRetainedPublisher.publish(orderTopic(it.equipment), jsonMapper.writeValueAsBytes(it)) }
            .all { it }
    }

    /** 설비마다 걸어 둔 작업지시 목록을 지운다. 내용이 빈 retained 를 걸면 브로커가 쥔 것을 버린다(RST-08). */
    fun clearOrderLists(): Boolean = equipmentService.findAll()
        .map { mqttRetainedPublisher.publish(orderTopic(it.equipmentCode), EMPTY_PAYLOAD) }
        .all { it }

    private fun orderTopic(equipmentCode: String): String = ORDER_TOPIC.format(equipmentCode)

    companion object {
        private const val CLOCK_TOPIC = "factory/clock"
        private const val ORDER_TOPIC = "factory/%s/order"
        private val EMPTY_PAYLOAD = ByteArray(0)
    }
}
