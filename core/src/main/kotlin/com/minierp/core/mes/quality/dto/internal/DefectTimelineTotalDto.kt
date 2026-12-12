package com.minierp.core.mes.quality.dto.internal

/** 불량 시간대의 모든 칸을 더한 것(DTL-07). */
data class DefectTimelineTotalDto(
    val defectQty: Long,
    val startupScrapQty: Long,
    val byType: List<DefectTypeQtyDto>,
)
