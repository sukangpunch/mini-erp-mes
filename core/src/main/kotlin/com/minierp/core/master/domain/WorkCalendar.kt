package com.minierp.core.master.domain

import com.minierp.core.global.domain.MirrorsTable
import java.time.LocalDate

/** 근무 달력의 하루. 그날이 근무일인지. */
@MirrorsTable("work_calendar")
data class WorkCalendar(
    val workDate: LocalDate,
    val isWorkingDay: Boolean,
)
