package com.minierp.core.erp.salesorder.domain

import com.minierp.core.global.domain.MirrorsTable
import java.time.LocalDate

/** 수주의 줄. 무엇을 몇 개 언제까지. */
@MirrorsTable("sales_order_line")
data class SalesOrderLine(
    val salesOrderLineId: Long,
    val salesOrderId: Long,
    /** 한 수주 안에서 1부터 매기는 줄 번호 */
    val lineNo: Long,
    /** 완제품 */
    val itemId: Long,
    val orderQty: Long,
    val dueDate: LocalDate,
    val status: OrderLineStatus,
)
