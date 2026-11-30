package com.minierp.core.production.dto.internal

import java.time.LocalDateTime

/** 작업지시 하나가 한 교대에 찍은 사이클의 수와 그 가운데 마지막 것이 찍힌 시각. */
data class ShiftCycleCountDto(
    val shiftId: Long,
    val cycleCount: Long,
    val lastOccurredAt: LocalDateTime,
)
