package com.minierp.core.mcp.stock.dto.response

import com.minierp.core.erp.stock.dto.internal.ItemStockDto
import com.minierp.core.master.domain.Item
import com.minierp.core.master.domain.ItemType
import com.minierp.core.master.domain.ItemUnit
import java.math.BigDecimal

/** 재고 도구의 답. 쓸 수 있는 수 = 창고에 있는 수 - 예약된 수. 원자재는 무게라 소수가 있다. */
data class StockToolResponse(
    val itemCode: String,
    val itemName: String,
    val itemType: ItemType,
    val unit: ItemUnit,
    val onHandQty: BigDecimal,
    val reservedQty: BigDecimal,
    val availableQty: BigDecimal,
    /** 늦은 것부터 */
    val recentMovements: List<StockMovementToolResponse>,
) {
    companion object {
        fun of(
            item: Item,
            stock: ItemStockDto,
        ) = StockToolResponse(
            itemCode = item.itemCode,
            itemName = item.itemName,
            itemType = item.itemType,
            unit = item.unit,
            onHandQty = stock.onHandQty,
            reservedQty = stock.reservedQty,
            availableQty = stock.onHandQty - stock.reservedQty,
            recentMovements = stock.recentMovements.map(StockMovementToolResponse::from),
        )
    }
}
