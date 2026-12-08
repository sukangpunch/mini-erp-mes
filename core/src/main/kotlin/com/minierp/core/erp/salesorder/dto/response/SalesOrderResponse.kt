package com.minierp.core.erp.salesorder.dto.response

import com.minierp.core.erp.salesorder.dto.internal.SalesOrderHeadDto
import com.minierp.core.erp.salesorder.dto.internal.SalesOrderLineDto
import java.time.LocalDateTime

data class SalesOrderResponse(
    val orderNo: String,
    val customerId: Long,
    val customerName: String,
    val customerPoNo: String?,
    val orderedAt: LocalDateTime,
    val lines: List<SalesOrderLineResponse>,
) {
    companion object {
        fun of(
            head: SalesOrderHeadDto,
            lines: List<SalesOrderLineDto>,
        ) = SalesOrderResponse(
            orderNo = head.orderNo,
            customerId = head.customerId,
            customerName = head.customerName,
            customerPoNo = head.customerPoNo,
            orderedAt = head.orderedAt,
            lines = lines.map(SalesOrderLineResponse::from),
        )
    }
}
