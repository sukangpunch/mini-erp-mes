package com.minierp.core.erp.salesorder.domain

import com.minierp.core.global.domain.MirrorsTable
import java.time.LocalDateTime

/** 수주의 머리. 누가 언제 주문했는가. */
@MirrorsTable("sales_order")
data class SalesOrder(
    val salesOrderId: Long,
    /** 우리 쪽 수주번호. core 가 매긴다 */
    val orderNo: String,
    val customerId: Long,
    /** 고객 발주번호. 고객이 자기 주문에 붙인 번호이고 전화 주문처럼 없을 수 있다 */
    val customerPoNo: String?,
    val orderedAt: LocalDateTime,
)
