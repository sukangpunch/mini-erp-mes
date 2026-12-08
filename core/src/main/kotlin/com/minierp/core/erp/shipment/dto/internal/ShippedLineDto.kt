package com.minierp.core.erp.shipment.dto.internal

/** 보낸 수주 줄. */
data class ShippedLineDto(
    val orderNo: String,
    val lineNo: Long,
    val shipmentNo: String,
    val qty: Long,
)
