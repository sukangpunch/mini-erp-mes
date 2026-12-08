package com.minierp.core.mes.dispatch.policy

import com.minierp.core.mes.dispatch.dto.internal.ClockMessageDto
import com.minierp.core.mes.dispatch.dto.internal.OrderListMessageDto
import com.minierp.core.mes.dispatch.dto.internal.OrderMessageDto
import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.domain.GameClockChange
import com.minierp.core.master.domain.Equipment
import com.minierp.core.master.domain.WorkDay
import com.minierp.core.mes.workorder.dto.internal.UnfinishedWorkOrderDto
import java.time.LocalDate
import java.time.LocalDateTime

/** 설비에 거는 시계와 작업지시 목록을 만든다(PUB-01 ~ PUB-03). */
object DispatchMessageCalculator {

    /** 계약의 시각 모양. 1000분의 1초까지 늘 적는다 */
    const val TIME_PATTERN = "yyyy-MM-dd'T'HH:mm:ss.SSS"

    /** 지금의 게임 시각이 아니라 그 줄의 기준을 담는다. 설비가 지금을 스스로 계산하므로 시계가 바뀔 때만 다시 건다(PUB-01). */
    fun clockMessage(change: GameClockChange): ClockMessageDto =
        ClockMessageDto(change.baseReal, change.baseGame, change.speed, paused = change.changeType == ClockChangeType.PAUSE)

    /** 등록된 설비마다 하나. 할 일이 없는 설비도 빈 목록을 받아야 찍어도 되는 마지막 시각이 늘어난다(PUB-02). */
    fun orderLists(
        equipments: List<Equipment>,
        unfinished: List<UnfinishedWorkOrderDto>,
        publishedAt: LocalDateTime,
        validUntil: LocalDateTime,
    ): List<OrderListMessageDto> {
        val equipmentIdToOrders = unfinished.groupBy { it.equipmentId }
        return equipments.map { equipment ->
            val orders = equipmentIdToOrders[equipment.equipmentId].orEmpty()
                .sortedWith(compareBy({ it.plannedStartAt }, { it.workOrderNo }))
                .map { OrderMessageDto(it.workOrderNo, it.moldCode, it.itemCode, it.plannedQty, it.plannedStartAt, it.plannedEndAt) }
            OrderListMessageDto(equipment.equipmentCode, publishedAt, validUntil, orders)
        }
    }

    /** 다음 계획이 만들 작업지시가 시작할 수 있는 때(그 작업일의 다음 근무일 06시)까지 찍는다. 달력에 다음 근무일이 없으면 다음 날이다(PUB-03). */
    fun validUntil(
        nextPlanWorkDate: LocalDate,
        nextWorkingDay: LocalDate?,
    ): LocalDateTime = WorkDay.startOf(nextWorkingDay ?: nextPlanWorkDate.plusDays(1))
}
