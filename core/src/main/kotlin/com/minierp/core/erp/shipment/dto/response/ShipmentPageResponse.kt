package com.minierp.core.erp.shipment.dto.response

/** 출하 목록의 한 쪽. */
data class ShipmentPageResponse(
    val items: List<ShipmentSummaryResponse>,
    /** 0 부터 센 쪽 번호 */
    val page: Int,
    val size: Int,
    /** 전체 출하의 수 */
    val total: Long,
)
