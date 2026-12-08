package com.minierp.core.erp.salesorder.dto.internal

import java.time.LocalDate

data class NewSalesOrderLineDto(
    val itemId: Long,
    /** 다시 온 주문과 내용을 비교할 때 쓴다 */
    val itemCode: String,
    val orderQty: Long,
    val dueDate: LocalDate,
)
