package com.minierp.core.erp.stock.domain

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

    /** 정정(+ 또는 -). 마감 뒤에 늦게 온 생산 기록으로 생산 입고를 고친 것. 원인은 작업지시 */
    ADJUSTMENT,
}
