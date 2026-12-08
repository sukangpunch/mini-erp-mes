package com.minierp.core.erp.salesorder.dto.internal

import com.minierp.core.erp.salesorder.domain.OrderLineStatus
import java.time.LocalDate

/** 수주의 줄을 품목의 코드와 이름과 함께 읽은 결과. */
data class SalesOrderLineDto(
    val lineNo: Long,
    val itemCode: String,
    val itemName: String,
    val orderQty: Long,
    val dueDate: LocalDate,
    val status: OrderLineStatus,
)
