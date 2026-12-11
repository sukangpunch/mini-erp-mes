package com.minierp.core.erp.stock.dto.internal

import com.minierp.core.master.domain.ItemType

/** 완제품이나 성형품 하나의 장부 재고. 재고의 줄이 없는 품목은 0 이다. 개수라 정수다. */
data class ProductStockDto(
    val itemCode: String,
    val itemName: String,
    val itemType: ItemType,
    val onHandQty: Long,
    val reservedQty: Long,
)
