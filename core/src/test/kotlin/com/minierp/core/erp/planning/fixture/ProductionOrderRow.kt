package com.minierp.core.erp.planning.fixture

/** 테스트가 확인하려고 읽는 생산오더 한 건. 사출의 생산오더는 그것을 쓰는 조립의 품목(parentItemCode)을 가진다. */
data class ProductionOrderRow(
    val productionOrderNo: String,
    val orderNo: String,
    val lineNo: Long,
    val itemCode: String,
    val requiredQty: Long,
    val plannedQty: Long,
    val status: String,
    val parentItemCode: String?,
)
