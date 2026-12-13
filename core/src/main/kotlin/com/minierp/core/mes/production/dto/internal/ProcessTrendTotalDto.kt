package com.minierp.core.mes.production.dto.internal

import com.minierp.core.mes.production.domain.ProcessValue

/** 공정값 추이의 기간 전체(PTR-06). 평균은 칸 평균의 평균이 아니라 모든 사이클의 평균이다. */
data class ProcessTrendTotalDto(
    val cycleCount: Long,
    val values: Map<ProcessValue, ProcessStatDto>,
)
