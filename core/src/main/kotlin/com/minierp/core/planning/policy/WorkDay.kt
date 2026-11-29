package com.minierp.core.planning.policy

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** 작업일. 06시에 시작해 다음 날 06시에 끝난다. 달력의 날짜와 달라서 새벽의 생산은 전날 작업일에 속한다. */
object WorkDay {

    // 주간조가 시작하는 시각
    private val START_TIME: LocalTime = LocalTime.of(6, 0)

    fun dateOf(at: LocalDateTime): LocalDate = if (at.toLocalTime() < START_TIME) at.toLocalDate().minusDays(1) else at.toLocalDate()

    fun startOf(workDate: LocalDate): LocalDateTime = workDate.atTime(START_TIME)

    fun endOf(workDate: LocalDate): LocalDateTime = startOf(workDate.plusDays(1))
}
