package com.minierp.core.mes.workorder.dto.internal

import java.time.LocalDate
import java.time.LocalDateTime

/** 작업지시가 놓인 자리. 설비, 작업일, 계획한 시작과 끝. */
data class WorkOrderPlaceDto(
    val equipmentId: Long,
    val equipmentCode: String,
    val workDate: LocalDate,
    val startAt: LocalDateTime,
    val endAt: LocalDateTime,
)
