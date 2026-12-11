package com.minierp.core.erp.stock.dto.response

import com.minierp.core.erp.stock.dto.internal.ProductStockDto
import com.minierp.core.master.domain.ItemType

/** 재고 표의 한 줄. 장부 그대로이고 만드는 중인 양은 넣지 않는다(INV-03). */
data class ProductStockResponse(
    val itemCode: String,
    val itemName: String,
    val itemType: ItemType,
    /** 창고에 있는 수 */
    val onHandQty: Long,
    /** 그 가운데 수주 줄 몫으로 잡힌 수 */
    val reservedQty: Long,
    /** 쓸 수 있는 수 = 현재고 - 예약 */
    val availableQty: Long,
) {
    companion object {
        fun from(stock: ProductStockDto) = ProductStockResponse(
            itemCode = stock.itemCode,
            itemName = stock.itemName,
            itemType = stock.itemType,
            onHandQty = stock.onHandQty,
            reservedQty = stock.reservedQty,
            availableQty = stock.onHandQty - stock.reservedQty,
        )
    }
}
