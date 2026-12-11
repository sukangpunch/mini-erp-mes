package com.minierp.core.mes.quality.dto.internal

import java.math.BigDecimal

/**
 * 불량 요약의 묶음 하나를 DB 에서 더한 수량. 비율은 서비스가 낸다.
 * 예상 불량 수는 작업지시마다 만든 수량 x (1 - 금형의 예상 수율)의 합이고, 불량 유형으로 묶으면 비어 있다.
 */
data class DefectSummaryRowDto(
    val groupKey: String,
    val groupName: String,
    val producedQty: Long,
    val defectQty: Long,
    val startupScrapQty: Long,
    val expectedDefectQty: BigDecimal?,
)
