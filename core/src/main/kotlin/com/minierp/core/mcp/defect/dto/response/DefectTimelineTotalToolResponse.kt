package com.minierp.core.mcp.defect.dto.response

import com.minierp.core.mes.quality.dto.internal.DefectTimelineTotalDto

/** 불량 시간대의 전체. beyondBucketsDefectQty 는 칸의 상한을 넘겨 늦게 찾아 칸에 들지 않았지만 전체에는 더한 불량의 수다. */
data class DefectTimelineTotalToolResponse(
    val defectQty: Long,
    val startupScrapQty: Long,
    val byType: List<DefectTypeQtyToolResponse>,
    val beyondBucketsDefectQty: Long,
) {
    companion object {
        fun from(total: DefectTimelineTotalDto) = DefectTimelineTotalToolResponse(
            defectQty = total.defectQty,
            startupScrapQty = total.startupScrapQty,
            byType = total.byType.map(DefectTypeQtyToolResponse::from),
            beyondBucketsDefectQty = total.beyondBucketsDefectQty,
        )
    }
}
