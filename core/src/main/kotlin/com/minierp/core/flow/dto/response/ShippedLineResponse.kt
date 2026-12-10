package com.minierp.core.flow.dto.response

import com.minierp.core.erp.shipment.dto.internal.ShippedLineDto

/** 보낸 수주 줄. */
data class ShippedLineResponse(
    val orderNo: String,
    val lineNo: Long,
    val shipmentNo: String,
    val qty: Long,
) {
    companion object {
        fun from(line: ShippedLineDto) = ShippedLineResponse(line.orderNo, line.lineNo, line.shipmentNo, line.qty)
    }
}
