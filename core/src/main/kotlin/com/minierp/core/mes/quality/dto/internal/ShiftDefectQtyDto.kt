package com.minierp.core.mes.quality.dto.internal

/** 작업지시 하나에서 한 교대에 발견한 불량 수량의 합. 그 작업일 밖에서 발견한 것은 교대가 비어 있다. */
data class ShiftDefectQtyDto(
    val shiftId: Long?,
    val defectQty: Long,
)
