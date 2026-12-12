package com.minierp.core.mes.quality.dto.internal

/** 불량 유형 하나의 불량 수. */
data class DefectTypeQtyDto(
    val defectTypeCode: String,
    val defectQty: Long,
)
