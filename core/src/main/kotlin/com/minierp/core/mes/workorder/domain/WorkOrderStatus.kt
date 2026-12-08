package com.minierp.core.mes.workorder.domain

/** 작업지시의 상태. 값은 스키마의 검사 제약(ck_work_order_status)과 같다. */
enum class WorkOrderStatus {
    /** 설비에 내려감 */
    RELEASED,
    RUNNING,
    CLOSED,
    CANCELLED,
}
