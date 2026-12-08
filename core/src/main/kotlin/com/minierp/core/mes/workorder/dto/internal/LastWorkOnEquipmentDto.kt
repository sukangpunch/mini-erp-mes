package com.minierp.core.mes.workorder.dto.internal

import java.time.LocalDateTime

/** 설비에 잡힌 마지막 작업지시. 언제 비는지와 어떤 금형이 올라가 있는지를 알려 준다. */
data class LastWorkOnEquipmentDto(
    val moldId: Long,
    val plannedEndAt: LocalDateTime,
)
