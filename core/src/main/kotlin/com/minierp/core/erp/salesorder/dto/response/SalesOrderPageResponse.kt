package com.minierp.core.erp.salesorder.dto.response

/** 수주 목록의 한 쪽. */
data class SalesOrderPageResponse(
    val items: List<SalesOrderSummaryResponse>,
    /** 0 부터 센 쪽 번호 */
    val page: Int,
    val size: Int,
    /** 전체 수주의 수 */
    val total: Long,
)
