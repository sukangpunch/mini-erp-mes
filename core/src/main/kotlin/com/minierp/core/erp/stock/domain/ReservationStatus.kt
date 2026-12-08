package com.minierp.core.erp.stock.domain

/** 예약의 상태. 값은 스키마의 검사 제약(ck_stock_reservation_status)과 같다. */
enum class ReservationStatus {
    /** 잡아 둠. 쓸 수 있는 재고에서 빠져 있다 */
    ACTIVE,

    /** 출하되어 사라짐 */
    CONSUMED,

    /** 취소 등으로 풀림 */
    RELEASED,
}
