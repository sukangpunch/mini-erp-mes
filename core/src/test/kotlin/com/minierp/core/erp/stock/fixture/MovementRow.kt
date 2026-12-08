package com.minierp.core.erp.stock.fixture

/** 테스트가 확인하려고 읽는 재고 이동 한 건. 어느 품목이 무엇 때문에 몇 개 늘거나 줄었는가. */
data class MovementRow(
    val itemCode: String,
    val movementType: String,
    val qty: Long,
)
