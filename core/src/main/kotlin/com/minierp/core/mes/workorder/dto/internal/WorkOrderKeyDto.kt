package com.minierp.core.mes.workorder.dto.internal

import java.time.LocalDate

/** 작업지시 번호로 찾은 작업지시의 줄 번호와 작업일. */
data class WorkOrderKeyDto(
    val workOrderId: Long,
    val workDate: LocalDate,
)
