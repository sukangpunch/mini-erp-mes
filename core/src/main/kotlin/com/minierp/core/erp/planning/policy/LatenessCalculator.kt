package com.minierp.core.erp.planning.policy

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** 납기의 판정. 늦는 것은 저장하지 않고 이 계산으로 다시 구한다. */
object LatenessCalculator {

    /** 완제품이 준비되는 날. 작업일은 다음 날 06시에 끝나므로 마지막 조립 작업일의 다음 날이다. */
    fun readyDateAfter(lastAssemblyWorkDate: LocalDate): LocalDate = lastAssemblyWorkDate.plusDays(1)

    /** 준비되는 날이 납기보다 며칠 뒤인가. 납기일에 준비되면 맞춘 것이고 0 이다. */
    fun lateDays(
        readyDate: LocalDate,
        dueDate: LocalDate,
    ): Long = maxOf(0, ChronoUnit.DAYS.between(dueDate, readyDate))
}
