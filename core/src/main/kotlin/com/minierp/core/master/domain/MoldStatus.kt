package com.minierp.core.master.domain

/** 금형의 상태. 값은 스키마의 검사 제약(ck_mold_status)과 같다. */
enum class MoldStatus {
    AVAILABLE,

    /** 정비 중. 작업지시에 쓸 수 없다 */
    MAINTENANCE,
}
