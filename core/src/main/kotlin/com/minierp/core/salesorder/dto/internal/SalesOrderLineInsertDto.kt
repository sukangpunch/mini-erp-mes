package com.minierp.core.salesorder.dto.internal

import com.minierp.core.salesorder.domain.OrderLineStatus
import java.time.LocalDate

/** 수주 줄 한 줄을 넣을 때 SQL 에 넘기는 값. 줄 번호(sales_order_line_id)는 SQL 안에서 시퀀스로 받는다. */
data class SalesOrderLineInsertDto(
    val salesOrderId: Long,
    val lineNo: Long,
    val itemId: Long,
    val orderQty: Long,
    val dueDate: LocalDate,
    val status: OrderLineStatus,
)
