package com.minierp.core.mcp.support

import com.minierp.core.global.exception.BusinessException

/**
 * 도구 안에서 난 업무 오류. MCP 서버는 이것을 오류 결과(isError)로 돌려준다.
 * 에이전트는 메시지 글자만 받으므로 오류 코드와 어느 값이 틀렸는지를 메시지에 함께 담는다.
 * Spring AI 는 오류 글을 "이 메시지 + 줄바꿈 + 맨 안쪽 원인의 메시지"로 만든다. 첫 줄이 에이전트가 읽을 답이다.
 */
class ToolCallException(
    cause: BusinessException,
) : RuntimeException(describe(cause), cause) {

    companion object {
        private fun describe(cause: BusinessException): String {
            val details = cause.details.takeIf { it.isNotEmpty() }?.joinToString(", ", " (", ")") ?: ""
            return "${cause.errorCode.code}: ${cause.errorCode.message}$details"
        }
    }
}

/** 도구의 몸통을 감싸 업무 오류를 도구의 오류로 바꾼다. */
inline fun <T> toolCall(block: () -> T): T =
    try {
        block()
    } catch (e: BusinessException) {
        throw ToolCallException(e)
    }
