package com.minierp.core.erp.stock.fixture

/** 테스트가 확인하려고 읽는 예약 한 건. 어느 수주 줄이 어느 품목을 몇 개 잡았는가. */
data class ReservationRow(
    val orderNo: String,
    val lineNo: Long,
    val itemCode: String,
    val qty: Long,
    val source: String,
    val status: String,
)
