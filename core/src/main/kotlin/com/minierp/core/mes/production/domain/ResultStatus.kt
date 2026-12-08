package com.minierp.core.mes.production.domain

/** 생산실적의 상태. 값은 스키마의 검사 제약(ck_production_result_status)과 같다. */
enum class ResultStatus {
    /** 다시 계산되는 중 */
    OPEN,

    /** 마감됨. 재고에 반영됨 */
    CLOSED,
}
