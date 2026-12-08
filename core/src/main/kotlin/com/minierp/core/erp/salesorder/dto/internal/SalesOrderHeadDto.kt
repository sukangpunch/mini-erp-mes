package com.minierp.core.erp.salesorder.dto.internal

import java.time.LocalDateTime

/** 수주의 머리를 고객 이름과 함께 읽은 결과. */
data class SalesOrderHeadDto(
    val orderNo: String,
    val customerId: Long,
    val customerName: String,
    val customerPoNo: String?,
    val orderedAt: LocalDateTime,
)
