package com.minierp.core.mcp.defect.dto.response

import com.minierp.core.mes.quality.dto.internal.DefectTimelineTotalDto

/** 불량 시간대의 모든 칸을 더한 것. */
data class DefectTimelineTotalToolResponse(
    val defectQty: Long,
    val startupScrapQty: Long,
    val byType: List<DefectTypeQtyToolResponse>,
) {
    companion object {
        fun from(total: DefectTimelineTotalDto) = DefectTimelineTotalToolResponse(
            defectQty = total.defectQty,
            startupScrapQty = total.startupScrapQty,
            byType = total.byType.map(DefectTypeQtyToolResponse::from),
        )
    }
}
