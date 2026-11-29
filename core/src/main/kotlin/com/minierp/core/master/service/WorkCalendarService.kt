package com.minierp.core.master.service

import com.minierp.core.master.domain.WorkingDays
import com.minierp.core.master.mapper.WorkCalendarMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate

@Service
class WorkCalendarService(
    private val workCalendarMapper: WorkCalendarMapper,
) {

    /** 그날 뒤의 근무일들. 계획이 줄마다 달력을 다시 읽지 않도록 한 번에 읽어 넘긴다. */
    @Transactional(readOnly = true)
    fun findWorkingDaysAfter(date: LocalDate): WorkingDays = WorkingDays(workCalendarMapper.findWorkingDatesAfter(date))
}
