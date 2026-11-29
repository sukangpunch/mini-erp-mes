package com.minierp.core.master.domain

/** 금형의 종류. 값은 스키마의 검사 제약(ck_mold_mold_type)과 같다. */
enum class MoldType {
    INJECTION_MOLD,

    /** 조립의 받침대 */
    ASSEMBLY_JIG,
}
