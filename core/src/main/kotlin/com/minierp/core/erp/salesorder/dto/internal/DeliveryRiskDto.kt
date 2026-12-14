package com.minierp.core.erp.salesorder.dto.internal

import java.time.LocalDate

/** 납기 위험 점검의 결과. 위험한 줄만 담고 기간 안 전체 줄 수를 함께 준다(DLR-03). */
data class DeliveryRiskDto(
    val withinDays: Int,
    val baseDate: LocalDate,
    val dueLimit: LocalDate,
    val totalLineCount: Long,
    val riskyLineCount: Long,
    val lines: List<DeliveryRiskLineDto>,
)
