package com.minierp.core.erp.shipment.fixture

/** 테스트가 확인하려고 읽는 출하 한 건. 어느 수주 줄을 몇 개 보냈는가. */
data class ShipmentRow(
    val orderNo: String,
    val lineNo: Long,
    val shipmentNo: String,
    val qty: Long,
)
