package com.minierp.core.mes.quality.dto.internal

/** 불량 시간대의 전체(DTL-07). 칸의 상한을 넘겨 찾아 칸에 들지 않은 불량도 더하고, 그 수를 beyondBucketsDefectQty 로 따로 보인다(DTL-04). */
data class DefectTimelineTotalDto(
    val defectQty: Long,
    val startupScrapQty: Long,
    val byType: List<DefectTypeQtyDto>,
    val beyondBucketsDefectQty: Long,
)
