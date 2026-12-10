package com.minierp.core.flow.exception

import com.minierp.core.global.exception.ErrorCode
import org.springframework.http.HttpStatus

/** 초기화의 오류 코드. */
enum class ResetErrorCode(
    override val status: HttpStatus,
    override val code: String,
    override val message: String,
) : ErrorCode {
    // 정상 시각 버전에는 이 기능이 없는 것으로 본다(RST-07)
    RESET_DISABLED(HttpStatus.NOT_FOUND, "RESET_DISABLED", "이 환경에서는 처음 상태로 되돌릴 수 없습니다"),
}
