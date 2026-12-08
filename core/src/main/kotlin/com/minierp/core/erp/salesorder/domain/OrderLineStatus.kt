package com.minierp.core.erp.salesorder.domain

/** 수주 줄의 상태. 값은 스키마의 검사 제약(ck_sales_order_line_status)과 같다. */
enum class OrderLineStatus {
    /** 접수됨. 아직 계획하지 않았다 */
    OPEN,

    /** 예약과 생산오더가 만들어짐 */
    PLANNED,

    /** 전량 출하됨 */
    SHIPPED,

    CANCELLED,
}
