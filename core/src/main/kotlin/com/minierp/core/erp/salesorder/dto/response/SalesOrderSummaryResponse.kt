package com.minierp.core.erp.salesorder.dto.response

import com.minierp.core.erp.salesorder.dto.internal.SalesOrderSummaryDto
import java.time.LocalDateTime

data class SalesOrderSummaryResponse(
    val orderNo: String,
    val customerId: Long,
    val customerName: String,
    val customerPoNo: String?,
    val orderedAt: LocalDateTime,
    val lineCount: Long,
) {
    companion object {
        fun from(summary: SalesOrderSummaryDto) = SalesOrderSummaryResponse(
            orderNo = summary.orderNo,
            customerId = summary.customerId,
            customerName = summary.customerName,
            customerPoNo = summary.customerPoNo,
            orderedAt = summary.orderedAt,
            lineCount = summary.lineCount,
        )
    }
}
