package com.minierp.core.mes.workorder.dto.internal

import java.time.LocalDate
import java.time.LocalDateTime

/** 옮겨 갈 설비에서 그 작업일까지의 마지막 작업지시. 언제 비는지와 어떤 금형이 올라가 있는지를 알려 준다. */
data class PrecedingWorkDto(
    val moldId: Long,
    val workDate: LocalDate,
    val plannedEndAt: LocalDateTime,
)
