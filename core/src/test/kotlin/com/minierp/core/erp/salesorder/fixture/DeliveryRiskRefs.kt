package com.minierp.core.erp.salesorder.fixture

/** 납기 위험 시나리오 공장의 줄 번호. A는 부족하지만 만들 예정이 있고, B는 예약이 찼고, C는 납기가 지났다. */
data class DeliveryRiskRefs(
    val itemId: Long,
    val lineAId: Long,
    val lineBId: Long,
    val lineCId: Long,
)
