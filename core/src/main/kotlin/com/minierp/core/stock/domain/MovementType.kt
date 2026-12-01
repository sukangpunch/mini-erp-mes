package com.minierp.core.stock.domain

/** 재고가 왜 움직였는가. 값은 스키마의 검사 제약(ck_stock_movement_movement_type)과 같다. */
enum class MovementType {
    /** 자재 입고(+). 원인은 발주 */
    RECEIPT,

    /** 자재 투입(-). 원인은 투입 사건 */
    CHARGE,

    /** 생산 입고(+). 원인은 작업지시 */
    PRODUCTION,

    /** 조립이 성형품을 씀(-). 원인은 작업지시 */
    CONSUMPTION,

    /** 출하(-). 원인은 출하 */
    SHIPMENT,
}
