package com.minierp.core.global.exception

import org.springframework.http.HttpStatus

/**
 * 업무 오류의 종류. 업무마다 이 인터페이스를 구현한 enum 을 둔다.
 * code 는 응답에 그대로 나가는 글자이고, 테스트는 예외의 타입이 아니라 이 code 를 확인한다.
 */
interface ErrorCode {
    val status: HttpStatus
    val code: String
    val message: String
}
