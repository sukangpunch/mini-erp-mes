package com.minierp.core.global.exception

/**
 * 업무 규칙을 어겼을 때 던지는 예외. 업무마다 예외 클래스를 만들지 않고 오류 코드로 구분한다.
 *
 * @param details 어느 줄의 무엇이 틀렸는지처럼, 코드의 메시지에 덧붙일 구체적인 내용
 */
class BusinessException(
    val errorCode: ErrorCode,
    val details: List<String> = emptyList(),
) : RuntimeException(errorCode.message)
