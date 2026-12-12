package com.minierp.core.mcp.defect.dto.response

import com.minierp.core.mes.quality.dto.internal.DefectTypeQtyDto

/** 불량 유형 하나의 불량 수. */
data class DefectTypeQtyToolResponse(
    val defectTypeCode: String,
    val defectQty: Long,
) {
    companion object {
        fun from(typeQty: DefectTypeQtyDto) = DefectTypeQtyToolResponse(
            defectTypeCode = typeQty.defectTypeCode,
            defectQty = typeQty.defectQty,
        )
    }
}
