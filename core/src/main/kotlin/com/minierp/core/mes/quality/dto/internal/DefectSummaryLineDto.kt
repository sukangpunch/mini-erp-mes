package com.minierp.core.mes.quality.dto.internal

import java.math.BigDecimal

/**
 * 불량 요약의 줄 하나. 비율은 소수 넷째 자리까지다.
 * 만든 수량이 0 이면 비율이 비고, 불량 유형으로 묶은 줄은 예상이 비어 있다(DEF-04).
 */
data class DefectSummaryLineDto(
    val groupKey: String,
    val groupName: String,
    val producedQty: Long,
    val defectQty: Long,
    val defectRate: BigDecimal?,
    val expectedDefectQty: BigDecimal?,
    val expectedDefectRate: BigDecimal?,
    val rateGap: BigDecimal?,
    val startupScrapQty: Long,
)
