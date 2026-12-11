package com.minierp.core.mcp.salesorder.dto.response

import com.minierp.core.erp.salesorder.domain.OrderLineStatus
import com.minierp.core.erp.salesorder.dto.internal.SalesOrderLineDto
import java.time.LocalDate

data class SalesOrderLineToolResponse(
    val lineNo: Long,
    val itemCode: String,
    val itemName: String,
    val orderQty: Long,
    val dueDate: LocalDate,
    val status: OrderLineStatus,
) {
    companion object {
        fun from(line: SalesOrderLineDto) =
            SalesOrderLineToolResponse(line.lineNo, line.itemCode, line.itemName, line.orderQty, line.dueDate, line.status)
    }
}
