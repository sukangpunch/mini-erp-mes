package com.minierp.core.quality.dto.internal

/** 작업지시 하나에서 한 교대에 발견한 불량 수량의 합. */
data class ShiftDefectQtyDto(
    val shiftId: Long,
    val defectQty: Long,
)
