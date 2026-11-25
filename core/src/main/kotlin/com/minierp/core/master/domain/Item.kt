package com.minierp.core.master.domain

/** 품목. 사고, 만들고, 파는 모든 물건. */
data class Item(
    val itemId: Long,
    val itemCode: String,
    val itemName: String,
    val itemType: ItemType,
    val unit: String,
)
