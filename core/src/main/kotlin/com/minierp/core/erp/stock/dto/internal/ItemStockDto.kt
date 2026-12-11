package com.minierp.core.erp.stock.dto.internal

import java.math.BigDecimal

/** 품목 하나의 재고와 최근 이동. 원자재는 무게라 소수가 있다. 재고의 줄이 없는 품목은 0 이다. */
data class ItemStockDto(
    val onHandQty: BigDecimal,
    val reservedQty: BigDecimal,
    /** 늦은 것부터 */
    val recentMovements: List<RecentMovementDto>,
)
