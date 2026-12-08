package com.minierp.core.erp.salesorder.dto.internal

import java.time.LocalDateTime

/** 검증을 마치고 저장하러 넘기는 수주. 품목은 이미 번호로 바뀌어 있다. */
data class NewSalesOrderDto(
    val customerId: Long,
    val customerPoNo: String?,
    val orderedAt: LocalDateTime,
    val lines: List<NewSalesOrderLineDto>,
)
