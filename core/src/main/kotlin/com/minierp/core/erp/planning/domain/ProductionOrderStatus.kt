package com.minierp.core.erp.planning.domain

/** 생산오더의 상태. 값은 스키마의 검사 제약(ck_production_order_status)과 같다. */
enum class ProductionOrderStatus {
    PLANNED,
    IN_PROGRESS,
    COMPLETED,
    CANCELLED,
}
