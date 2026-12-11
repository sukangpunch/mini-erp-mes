package com.minierp.core.erp.salesorder.dto.internal

/** 수주 한 건의 머리와 줄. 다른 모듈(mcp)이 API 의 응답 모양에 기대지 않고 읽도록 내부의 모양으로 돌려준다. */
data class SalesOrderDetailDto(
    val head: SalesOrderHeadDto,
    val lines: List<SalesOrderLineDto>,
)
