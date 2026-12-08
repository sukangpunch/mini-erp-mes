package com.minierp.core.erp.stock.dto.internal

/** 예약된 수가 현재고보다 많은 품목과 넘친 수량. 정정으로 실물이 줄었는데 다른 수주 줄 몫으로 잡힌 것이 있을 때 생긴다(RES-08-6). */
data class OverReservationDto(
    val itemId: Long,
    val overQty: Long,
)
