package com.minierp.core.mes.quality.dto.internal

/** 불량 시간대. 시각의 순서로 놓은 칸들과 전체의 합. */
data class DefectTimelineDto(
    val buckets: List<DefectTimelineBucketDto>,
    val total: DefectTimelineTotalDto,
)
