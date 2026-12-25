package com.minierp.core.change.exception

import com.minierp.core.global.exception.ErrorCode
import org.springframework.http.HttpStatus

/** 변경안의 오류 코드. */
enum class ChangeRequestErrorCode(
    override val status: HttpStatus,
    override val code: String,
    override val message: String,
) : ErrorCode {
    // 두 변경안이 같은 자리를 두고 미리보기를 계산하면 먼저 실행한 것 때문에 나중 것이 실패한다(APV-09). 공장 켜기도 막는다(APV-10)
    CHANGE_REQUEST_WAITING(HttpStatus.CONFLICT, "CHANGE_REQUEST_WAITING", "승인이나 실행을 기다리는 변경안이 있습니다"),

    CHANGE_REQUEST_NOT_FOUND(HttpStatus.NOT_FOUND, "CHANGE_REQUEST_NOT_FOUND", "변경안을 찾을 수 없습니다"),

    // 거절된 것은 다시 승인하지 않고, 승인한 것은 실행으로만 끝난다(APV-02, APV-04)
    CHANGE_REQUEST_NOT_PROPOSED(HttpStatus.CONFLICT, "CHANGE_REQUEST_NOT_PROPOSED", "등록됨인 변경안만 승인하거나 거절합니다"),

    // 실행은 승인됨만 한다(APV-06)
    CHANGE_REQUEST_NOT_APPROVED(HttpStatus.CONFLICT, "CHANGE_REQUEST_NOT_APPROVED", "승인된 변경안만 실행합니다"),

    // 작업지시를 두 번 바꾸지 않는다(APV-06)
    CHANGE_REQUEST_ALREADY_EXECUTED(HttpStatus.CONFLICT, "CHANGE_REQUEST_ALREADY_EXECUTED", "이미 실행한 변경안입니다"),

    // 승인 뒤 상황이 바뀌어 실행 실패로 끝났다. 실패한 상태는 남긴다(APV-03, APV-11)
    CHANGE_REQUEST_FAILED(HttpStatus.CONFLICT, "CHANGE_REQUEST_FAILED", "변경안을 실행하지 못했습니다"),
}
