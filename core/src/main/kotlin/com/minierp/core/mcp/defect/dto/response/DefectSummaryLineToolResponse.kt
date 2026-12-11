package com.minierp.core.mcp.defect.dto.response

import com.minierp.core.mes.quality.dto.internal.DefectSummaryLineDto
import java.math.BigDecimal

/**
 * 불량 요약의 줄 하나. 비율은 0.0917 처럼 소수다. 차이 = 불량률 - 예상 불량률이고 양수면 평소보다 나쁘다.
 * 만든 수량이 0 이면 비율이 비고, 불량 유형으로 묶은 줄은 예상이 비어 있다.
 */
data class DefectSummaryLineToolResponse(
    val groupKey: String,
    val groupName: String,
    val producedQty: Long,
    val defectQty: Long,
    val defectRate: BigDecimal?,
    val expectedDefectQty: BigDecimal?,
    val expectedDefectRate: BigDecimal?,
    val rateGap: BigDecimal?,
    val startupScrapQty: Long,
) {
    companion object {
        fun from(line: DefectSummaryLineDto) = DefectSummaryLineToolResponse(
            groupKey = line.groupKey,
            groupName = line.groupName,
            producedQty = line.producedQty,
            defectQty = line.defectQty,
            defectRate = line.defectRate,
            expectedDefectQty = line.expectedDefectQty,
            expectedDefectRate = line.expectedDefectRate,
            rateGap = line.rateGap,
            startupScrapQty = line.startupScrapQty,
        )
    }
}
