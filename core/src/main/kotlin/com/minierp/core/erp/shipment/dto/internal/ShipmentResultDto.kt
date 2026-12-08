package com.minierp.core.erp.shipment.dto.internal

/** 출하를 한 번 돌린 결과. 저장하지 않고 돌려주기만 한다. */
data class ShipmentResultDto(
    val shipped: List<ShippedLineDto>,
    val short: List<ShortLineDto>,
    val failed: List<FailedLineDto>,
)
