package com.minierp.core.mes.quality.dto.internal

/** 불량 요약. 묶음의 줄들과 거른 범위 전체의 합계(DEF-07). */
data class DefectSummaryDto(
    val lines: List<DefectSummaryLineDto>,
    val total: DefectSummaryLineDto,
)
