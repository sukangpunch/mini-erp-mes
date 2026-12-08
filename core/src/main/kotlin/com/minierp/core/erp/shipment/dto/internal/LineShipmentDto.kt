package com.minierp.core.erp.shipment.dto.internal

import com.minierp.core.erp.shipment.domain.Shipment

/** 수주 줄 하나를 보낸 결과. 보냈으면 출하가 있고, 모자라서 보내지 않았으면 출하 없이 모자란 수량이 있다. */
data class LineShipmentDto(
    val shipment: Shipment?,
    val shortQty: Long,
)
