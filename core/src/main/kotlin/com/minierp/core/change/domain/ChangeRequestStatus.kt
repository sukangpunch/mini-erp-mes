package com.minierp.core.change.domain

/** 변경안의 상태. 등록됨 → 승인됨 → 실행됨, 또는 거절됨, 실행 실패로 끝난다(APV-01 ~ APV-03). */
enum class ChangeRequestStatus {
    PROPOSED,
    APPROVED,
    REJECTED,
    EXECUTED,
    FAILED,
}
