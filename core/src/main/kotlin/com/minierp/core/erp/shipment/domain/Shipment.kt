package com.minierp.core.erp.shipment.domain

import com.minierp.core.global.domain.MirrorsTable
import java.time.LocalDateTime

/** 고객에게 보낸 기록. 수주 줄 하나를 여러 번에 나눠 보낼 수 있게 되어 있지만, 지금은 한 번에 다 보낸다(SHIP-02). */
@MirrorsTable("shipment")
data class Shipment(
    val shipmentId: Long,
    /** SH-보낸 날-순번 */
    val shipmentNo: String,
    val salesOrderLineId: Long,
    val qty: Long,
    val shippedAt: LocalDateTime,
)
