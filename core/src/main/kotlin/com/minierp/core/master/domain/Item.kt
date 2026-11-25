package com.minierp.core.master.domain

import com.minierp.core.global.domain.MirrorsTable

/** 품목. 사고, 만들고, 파는 모든 물건. */
@MirrorsTable("item")
data class Item(
    val itemId: Long,
    val itemCode: String,
    val itemName: String,
    val itemType: ItemType,
    /** EA 또는 KG */
    val unit: String,
)
