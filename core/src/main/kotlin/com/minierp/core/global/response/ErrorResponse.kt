package com.minierp.core.global.response

import com.minierp.core.global.exception.ErrorCode

/** 오류 응답의 모양. 모든 API 가 같은 모양으로 오류를 돌려준다. */
data class ErrorResponse(
    val code: String,
    val message: String,
    val details: List<String>,
) {
    companion object {
        fun of(
            errorCode: ErrorCode,
            details: List<String> = emptyList(),
        ) = ErrorResponse(errorCode.code, errorCode.message, details)
    }
}
