package com.minierp.core.mes.production.policy

import com.minierp.core.master.domain.Shift
import com.minierp.core.master.domain.WorkDay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** 작업지시와 교대가 끝났는지를 판정한다. 끝난 것의 실적을 마감한다. */
object ClosingCalculator {

    /** 지시한 수량을 다 만들었거나 작업일이 끝났으면 작업지시가 끝난다. 양품이 필요한 만큼인지는 보지 않는다(RES-04, RES-05). */
    fun isWorkOrderFinished(
        producedQty: Long,
        plannedQty: Long,
        workDate: LocalDate,
        now: LocalDateTime,
    ): Boolean = producedQty >= plannedQty || !now.isBefore(WorkDay.endOf(workDate))

    /** 그 작업일의 교대 가운데 지금 끝나 있는 것. */
    fun endedShiftIds(
        shifts: List<Shift>,
        workDate: LocalDate,
        now: LocalDateTime,
    ): Set<Long> = shifts.filter { !now.isBefore(endOf(it, workDate)) }.map { it.shiftId }.toSet()

    // 작업일이 시작하기 전에 시작하는 교대는 다음 날의 것이다. 끝 시각이 시작보다 이르면 자정을 넘긴다
    private fun endOf(
        shift: Shift,
        workDate: LocalDate,
    ): LocalDateTime {
        val start = LocalTime.parse(shift.startTime)
        val end = LocalTime.parse(shift.endTime)
        val startDate = if (start < WorkDay.startOf(workDate).toLocalTime()) workDate.plusDays(1) else workDate
        return if (end > start) startDate.atTime(end) else startDate.plusDays(1).atTime(end)
    }
}
