package com.minierp.core.erp.shipment.dto.internal

/** 예약된 완제품이 모자라 보내지 않은 수주 줄과 모자란 수량. 납기를 못 맞춘다는 것을 드러낸다(SHIP-02). */
data class ShortLineDto(
    val orderNo: String,
    val lineNo: Long,
    val shortQty: Long,
)
