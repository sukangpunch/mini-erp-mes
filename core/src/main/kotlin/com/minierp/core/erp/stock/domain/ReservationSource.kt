package com.minierp.core.erp.stock.domain

/** 예약한 재고가 어디서 왔는가. 값은 스키마의 검사 제약(ck_stock_reservation_source)과 같다. */
enum class ReservationSource {
    /** 계획할 때 창고에 있던 재고를 잡았다 */
    FROM_STOCK,

    /** 이 수주 줄을 위해 생산한 것이 입고될 때 잡았다 */
    FROM_PRODUCTION,
}
