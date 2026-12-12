package com.minierp.core.mes.quality.dto.internal

import java.time.LocalDateTime

/** 불량 시간대의 칸 하나(start 이상 end 미만). shift 는 교대 칸일 때만 DAY 나 NIGHT 다. */
data class DefectTimelineBucketDto(
    val start: LocalDateTime,
    val end: LocalDateTime,
    val shift: String?,
    val defectQty: Long,
    val startupScrapQty: Long,
    val byType: List<DefectTypeQtyDto>,
)
