package com.minierp.core.mcp.defect.dto.response

import com.minierp.core.mes.quality.domain.DefectGroupBy
import com.minierp.core.mes.quality.dto.internal.DefectSummaryDto
import java.time.LocalDate

/** 불량 요약 도구의 답. 받은 기간과 기준, 가장 나쁜 것부터 놓은 줄들, 거른 범위 전체의 합계. */
data class DefectSummaryToolResponse(
    val fromDate: LocalDate,
    val toDate: LocalDate,
    val groupBy: DefectGroupBy,
    val lines: List<DefectSummaryLineToolResponse>,
    val total: DefectSummaryLineToolResponse,
) {
    companion object {
        fun of(
            fromDate: LocalDate,
            toDate: LocalDate,
            groupBy: DefectGroupBy,
            summary: DefectSummaryDto,
        ) = DefectSummaryToolResponse(
            fromDate = fromDate,
            toDate = toDate,
            groupBy = groupBy,
            lines = summary.lines.map(DefectSummaryLineToolResponse::from),
            total = DefectSummaryLineToolResponse.from(summary.total),
        )
    }
}
