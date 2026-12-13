package com.minierp.core.mcp.salesorder.dto.response

import com.minierp.core.erp.salesorder.dto.internal.DeliveryRiskDto
import java.time.LocalDate

/** 납기 위험 도구의 답. 위험한 줄만 담고 기간 안 전체 줄 수를 함께 준다(DLR-03). */
data class DeliveryRiskToolResponse(
    val withinDays: Int,
    val baseDate: LocalDate,
    val dueLimit: LocalDate,
    val totalLineCount: Long,
    val riskyLineCount: Long,
    val lines: List<DeliveryRiskLineToolResponse>,
) {
    companion object {
        fun from(risk: DeliveryRiskDto) = DeliveryRiskToolResponse(
            withinDays = risk.withinDays,
            baseDate = risk.baseDate,
            dueLimit = risk.dueLimit,
            totalLineCount = risk.totalLineCount,
            riskyLineCount = risk.riskyLineCount,
            lines = risk.lines.map(DeliveryRiskLineToolResponse::from),
        )
    }
}
