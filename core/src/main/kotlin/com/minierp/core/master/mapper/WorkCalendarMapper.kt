package com.minierp.core.master.mapper

import org.apache.ibatis.annotations.Mapper
import java.time.LocalDate

@Mapper
interface WorkCalendarMapper {

    /** 그날 뒤의 근무일. 그날은 들어가지 않는다. 날짜의 순서다. */
    fun findWorkingDatesAfter(date: LocalDate): List<LocalDate>
}
