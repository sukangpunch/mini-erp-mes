package com.minierp.core.erp.shipment.dto.internal

import java.time.LocalDateTime

/** 출하 목록의 한 줄. 어느 수주 줄의 어느 품목을 몇 개, 언제 보냈는가. */
data class ShipmentSummaryDto(
    val shipmentNo: String,
    val orderNo: String,
    val lineNo: Long,
    val itemCode: String,
    val itemName: String,
    val qty: Long,
    val shippedAt: LocalDateTime,
)
