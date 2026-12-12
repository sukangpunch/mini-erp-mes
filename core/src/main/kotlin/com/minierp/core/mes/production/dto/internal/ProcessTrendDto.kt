package com.minierp.core.mes.production.dto.internal

/** 공정값 추이. 시각 순서의 칸들과 기간 전체. */
data class ProcessTrendDto(
    val buckets: List<ProcessTrendBucketDto>,
    val total: ProcessTrendTotalDto,
)
