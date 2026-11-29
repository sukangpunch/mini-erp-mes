package com.minierp.core.planning.policy

import java.time.LocalDate
import java.util.TreeSet

/** 근무 달력에서 읽어 온 근무일들. 계산이 DB 없이 다음 근무일을 찾을 수 있게 한다. */
class WorkingDays(
    days: Collection<LocalDate>,
) {

    private val days = TreeSet(days)

    /** 그날 다음의 근무일. 그날 자신은 답이 아니다. 달력에 더 없으면 null 이다. */
    fun nextAfter(date: LocalDate): LocalDate? = days.higher(date)

    /** 그날이 근무일이면 그날, 아니면 그 뒤의 첫 근무일. 달력에 더 없으면 null 이다. */
    fun firstOnOrAfter(date: LocalDate): LocalDate? = days.ceiling(date)
}
