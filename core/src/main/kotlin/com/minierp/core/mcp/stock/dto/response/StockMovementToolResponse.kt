package com.minierp.core.mcp.stock.dto.response

import com.minierp.core.erp.stock.domain.MovementType
import com.minierp.core.erp.stock.dto.internal.RecentMovementDto
import java.math.BigDecimal
import java.time.LocalDateTime

/** 재고 이동 한 건. 원인이 작업지시면 작업지시 번호가, 출하면 출하 번호가 있다. */
data class StockMovementToolResponse(
    val movementType: MovementType,
    /** 늘면 +, 줄면 - */
    val qty: BigDecimal,
    val occurredAt: LocalDateTime,
    val workOrderNo: String?,
    val shipmentNo: String?,
) {
    companion object {
        fun from(movement: RecentMovementDto) = StockMovementToolResponse(
            movementType = movement.movementType,
            qty = movement.qty,
            occurredAt = movement.occurredAt,
            workOrderNo = movement.workOrderNo,
            shipmentNo = movement.shipmentNo,
        )
    }
}
