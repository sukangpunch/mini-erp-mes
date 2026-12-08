package com.minierp.core.mes.production.dto.internal

/** 한 교대의 계산된 실적. */
data class ShiftResultDto(
    val shiftId: Long,
    val cycleCount: Long,
    val producedQty: Long,
    val defectQty: Long,
    val goodQty: Long,
)
