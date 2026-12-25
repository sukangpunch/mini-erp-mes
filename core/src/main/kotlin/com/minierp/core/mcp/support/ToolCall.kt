package com.minierp.core.mcp.support

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.exception.CommonErrorCode.INTERNAL_ERROR
import com.minierp.core.global.exception.ErrorCode
import org.slf4j.LoggerFactory

/**
 * 도구 안에서 난 오류. MCP 서버는 이것을 오류 결과(isError)로 돌려준다.
 * 에이전트는 메시지 글자만 받으므로 오류 코드와 어느 값이 틀렸는지를 메시지에 함께 담는다.
 * Spring AI 는 오류 글을 "이 메시지 + 줄바꿈 + 맨 안쪽 원인의 메시지"로 만든다. 첫 줄이 에이전트가 읽을 답이다.
 */
class ToolCallException(
    /** 호출 기록에 결과 코드로 남긴다 */
    val errorCode: ErrorCode,
    details: List<String> = emptyList(),
    cause: Throwable? = null,
    /** 실패했지만 커밋하고 호출 기록에 이을 변경안(APV-11). 비어 있으면 도구의 변경은 되돌아간다 */
    val keptChangeRequestId: Long? = null,
) : RuntimeException(describe(errorCode, details), cause) {

    companion object {
        private fun describe(
            errorCode: ErrorCode,
            details: List<String>,
        ): String {
            val detailText = details.takeIf { it.isNotEmpty() }?.joinToString(", ", " (", ")") ?: ""
            return "${errorCode.code}: ${errorCode.message}$detailText"
        }
    }
}

private val log = LoggerFactory.getLogger(ToolCallException::class.java)

/**
 * 도구의 몸통을 감싸 오류를 도구의 오류로 바꾼다.
 * 업무 오류가 아닌 예외는 원인을 붙이지 않는다. 붙이면 Spring AI 가 그 글을 에이전트에게 덧붙여 보낸다.
 */
fun <T> toolCall(block: () -> T): T =
    try {
        block()
    } catch (e: ToolCallException) {
        // 몸통이 이미 도구의 오류로 알린 것(실행 실패)
        throw e
    } catch (e: BusinessException) {
        throw ToolCallException(e.errorCode, e.details, e)
    } catch (e: Exception) {
        log.error("도구를 처리하지 못했다", e)
        throw ToolCallException(INTERNAL_ERROR)
    }
