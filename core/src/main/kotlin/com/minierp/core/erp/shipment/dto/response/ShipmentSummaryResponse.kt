package com.minierp.core.erp.shipment.dto.response

import com.minierp.core.erp.shipment.dto.internal.ShipmentSummaryDto
import java.time.LocalDateTime

data class ShipmentSummaryResponse(
    val shipmentNo: String,
    val orderNo: String,
    val lineNo: Long,
    val itemCode: String,
    val itemName: String,
    val qty: Long,
    val shippedAt: LocalDateTime,
) {
    companion object {
        fun from(summary: ShipmentSummaryDto) = ShipmentSummaryResponse(
            shipmentNo = summary.shipmentNo,
            orderNo = summary.orderNo,
            lineNo = summary.lineNo,
            itemCode = summary.itemCode,
            itemName = summary.itemName,
            qty = summary.qty,
            shippedAt = summary.shippedAt,
        )
    }
}
