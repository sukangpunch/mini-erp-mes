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

    // 비운 뒤에 옛 사이클이 들어오면 새 공장에 섞인다(RST-06-3). 시계는 멈춘 채로 남는다
    RESET_NOT_DRAINED(HttpStatus.CONFLICT, "RESET_NOT_DRAINED", "설비의 기록이 아직 들어오는 중입니다. 잠시 뒤에 다시 해 주세요"),
}
