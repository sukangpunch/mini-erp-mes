package com.minierp.core.master.dto.response

import com.minierp.core.master.domain.Item
import com.minierp.core.master.domain.ItemType

/** 선택 목록에 쓰는 품목. */
data class ItemResponse(
    val itemCode: String,
    val itemName: String,
    val itemType: ItemType,
) {
    companion object {
        fun from(item: Item) = ItemResponse(item.itemCode, item.itemName, item.itemType)
    }
}
