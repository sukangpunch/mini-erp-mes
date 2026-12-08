package com.minierp.core.mes.production.domain

/** 설비 상태. 값은 스키마의 검사 제약(ck_equipment_status_log_status)과 같다. */
enum class EquipmentStatus {
    /** 가동 */
    RUNNING,

    /** 대기. 일할 수 있는데 작업지시나 자재가 없다 */
    IDLE,

    /** 셋업. 금형을 바꿔 끼운다 */
    SETUP,

    /** 고장 */
    DOWN,

    /** 비가동. 쉬는 교대와 쉬는 날 */
    OFF,
}
