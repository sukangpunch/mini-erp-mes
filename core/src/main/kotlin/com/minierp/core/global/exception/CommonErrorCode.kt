package com.minierp.core.global.exception

import org.springframework.http.HttpStatus

/** 어느 업무에도 속하지 않는 오류. */
enum class CommonErrorCode(
    override val status: HttpStatus,
    override val code: String,
    override val message: String,
) : ErrorCode {
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "요청의 값이 올바르지 않습니다"),
    UNREADABLE_REQUEST(HttpStatus.BAD_REQUEST, "UNREADABLE_REQUEST", "요청의 본문을 읽을 수 없습니다"),

    /** 업무 오류가 아닌 예외. 원인의 글(SQL, 접속 주소)을 밖에 내보내지 않으려고 이 코드로만 알린다. */
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "요청을 처리하지 못했습니다"),
}
