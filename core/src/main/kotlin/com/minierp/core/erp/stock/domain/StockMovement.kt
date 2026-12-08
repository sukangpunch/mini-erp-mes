package com.minierp.core.erp.stock.domain

import com.minierp.core.global.domain.MirrorsTable
import java.math.BigDecimal
import java.time.LocalDateTime

/** 재고 이동 한 건. 현재고를 바꿀 때 같은 트랜잭션에서 남긴다. 원인 칸은 종류에 맞는 하나만 채운다. */
@MirrorsTable("stock_movement")
data class StockMovement(
    val movementId: Long,
    val itemId: Long,
    /** 원자재의 이동이면 채운다 */
    val lotId: Long?,
    val movementType: MovementType,
    /** 늘면 +, 줄면 - */
    val qty: BigDecimal,
    val occurredAt: LocalDateTime,
    val purchaseOrderId: Long?,
    val chargeId: Long?,
    val workOrderId: Long?,
    val shipmentId: Long?,
)
