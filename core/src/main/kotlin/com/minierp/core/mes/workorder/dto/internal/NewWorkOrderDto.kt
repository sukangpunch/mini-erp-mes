package com.minierp.core.mes.workorder.dto.internal

import java.time.LocalDate
import java.time.LocalDateTime

/** 새로 만들 작업지시 하나. 번호와 순번은 작업지시 서비스가 매긴다. */
data class NewWorkOrderDto(
    val productionOrderId: Long,
    val equipmentId: Long,
    val moldId: Long,
    val workDate: LocalDate,
    val plannedStartAt: LocalDateTime,
    val plannedEndAt: LocalDateTime,
    val plannedQty: Long,
)
