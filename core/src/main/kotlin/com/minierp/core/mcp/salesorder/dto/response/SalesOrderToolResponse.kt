package com.minierp.core.mcp.salesorder.dto.response

import com.minierp.core.erp.salesorder.dto.internal.SalesOrderDetailDto
import java.time.LocalDateTime

/** 수주 도구의 답. 에이전트가 쓰지 않는 내부 번호(고객 ID)는 넣지 않는다. */
data class SalesOrderToolResponse(
    val orderNo: String,
    val customerName: String,
    val customerPoNo: String?,
    val orderedAt: LocalDateTime,
    val lines: List<SalesOrderLineToolResponse>,
) {
    companion object {
        fun from(detail: SalesOrderDetailDto) = SalesOrderToolResponse(
            orderNo = detail.head.orderNo,
            customerName = detail.head.customerName,
            customerPoNo = detail.head.customerPoNo,
            orderedAt = detail.head.orderedAt,
            lines = detail.lines.map(SalesOrderLineToolResponse::from),
        )
    }
}
