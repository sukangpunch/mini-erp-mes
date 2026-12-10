package com.minierp.core.flow.dto.response

import com.minierp.core.erp.shipment.dto.internal.ShortLineDto

/** 재고가 모자라 보내지 못한 수주 줄. */
data class ShortLineResponse(
    val orderNo: String,
    val lineNo: Long,
    val shortQty: Long,
) {
    companion object {
        fun from(line: ShortLineDto) = ShortLineResponse(line.orderNo, line.lineNo, line.shortQty)
    }
}
