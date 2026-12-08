package com.minierp.core.mes.production.dto.internal

import java.time.LocalDateTime

/** 작업지시 하나가 한 교대에 찍은 사이클의 수와 그 가운데 마지막 것이 찍힌 시각. 어느 교대에도 들지 않으면 교대가 비어 있다. */
data class ShiftCycleCountDto(
    val shiftId: Long?,
    val cycleCount: Long,
    val lastOccurredAt: LocalDateTime,
)
