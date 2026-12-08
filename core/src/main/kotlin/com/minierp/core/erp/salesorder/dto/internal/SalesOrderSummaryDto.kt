package com.minierp.core.erp.salesorder.dto.internal

import java.time.LocalDateTime

/** 목록에 보이는 수주 한 줄. 줄의 내용은 담지 않고 줄 수만 센다. */
data class SalesOrderSummaryDto(
    val orderNo: String,
    val customerId: Long,
    val customerName: String,
    val customerPoNo: String?,
    val orderedAt: LocalDateTime,
    val lineCount: Long,
)
