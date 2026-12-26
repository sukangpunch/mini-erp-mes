package com.minierp.core.mcp.support

import com.minierp.core.global.exception.CommonErrorCode.INTERNAL_ERROR
import com.minierp.core.mcp.calllog.service.McpCallLogService
import org.aspectj.lang.ProceedingJoinPoint
import org.aspectj.lang.annotation.Around
import org.aspectj.lang.annotation.Aspect
import org.aspectj.lang.reflect.MethodSignature
import org.slf4j.LoggerFactory
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper

/**
 * MCP 도구(@McpTool)를 감싸 부를 때마다 호출 기록을 한 줄 남긴다. 조회와 변경을 가리지 않는다(2026-12-16에 사용자가 정함).
 * 도구마다 코드를 넣지 않고 여기서 감싸 새 도구도 빠지지 않는다(2026-12-21에 사용자가 정함).
 * 기록을 남기지 못하면 그 호출도 실패시킨다. 기록 없는 호출을 만들지 않으려는 것이다.
 */
@Aspect
@Component
class McpCallAuditAspect(
    private val mcpCallLogService: McpCallLogService,

    private val changeToolTransaction: ChangeToolTransaction,
    private val jsonMapper: JsonMapper,
) {

    @Around("@annotation(tool)")
    fun record(
        joinPoint: ProceedingJoinPoint,
        tool: McpTool,
    ): Any? {
        val userId = callerId() ?: failWithoutRecord("JWT 의 사용자를 찾지 못해 도구를 부르지 않았다: ${tool.name}", null)
        val call = Call(tool.name, userId, argumentsOf(joinPoint))

        return if (tool.annotations.readOnlyHint) recordAfter(joinPoint, call) else recordWithin(joinPoint, call)
    }

    // 조회 도구는 바꾸는 것이 없어 기록만 따로 커밋한다
    private fun recordAfter(
        joinPoint: ProceedingJoinPoint,
        call: Call,
    ): Any? {
        val outcome = runCatching { joinPoint.proceed() }
        recordSeparately(call, outcome.exceptionOrNull())
        return outcome.getOrThrow()
    }

    // 변경 도구는 변경과 성공한 호출의 기록을 함께 커밋한다(2026-12-25에 사용자가 정함).
    // 실패하면 변경을 되돌리고 기록만 따로 남긴다. 실행 실패처럼 남겨야 하는 실패는 기록과 함께 커밋한다(APV-11)
    private fun recordWithin(
        joinPoint: ProceedingJoinPoint,
        call: Call,
    ): Any? {
        val outcome = try {
            changeToolTransaction.run {
                val result = runCatching { joinPoint.proceed() }
                val kept = (result.exceptionOrNull() as? ToolCallException)?.takeIf { it.keptChangeRequestId != null }
                when {
                    result.isSuccess -> recordInTransaction(call, OK, (result.getOrNull() as? ChangeRequestLinked)?.changeRequestId)
                    kept != null -> recordInTransaction(call, kept.errorCode.code, kept.keptChangeRequestId)
                    // 되돌리려고 예외를 그대로 낸다
                    else -> result.getOrThrow()
                }
                result
            }
        } catch (e: ToolCallException) {
            recordSeparately(call, e)
            throw e
        } catch (e: Exception) {
            failWithoutRecord("호출 기록을 남기지 못했다: ${call.toolName}", e)
        }
        return outcome.getOrThrow()
    }

    private fun recordInTransaction(
        call: Call,
        resultCode: String,
        changeRequestId: Long?,
    ) {
        mcpCallLogService.recordInTransaction(call.toolName, call.userId, call.argumentsJson, resultCode, changeRequestId)
    }

    private fun recordSeparately(
        call: Call,
        failure: Throwable?,
    ) {
        val resultCode = failure?.let { (it as? ToolCallException)?.errorCode ?: INTERNAL_ERROR }?.code ?: OK
        try {
            mcpCallLogService.record(call.toolName, call.userId, call.argumentsJson, resultCode)
        } catch (e: Exception) {
            failWithoutRecord("호출 기록을 남기지 못했다: ${call.toolName}", e)
        }
    }

    // 기록에 남길 호출 하나
    private data class Call(
        val toolName: String,
        val userId: Long,
        val argumentsJson: String,
    )

    // 넘긴 값만 이름과 함께 적는다. 빠진 값(null)은 적지 않는다
    private fun argumentsOf(joinPoint: ProceedingJoinPoint): String {
        val names = (joinPoint.signature as MethodSignature).parameterNames
        val arguments = names.zip(joinPoint.args).filter { (_, value) -> value != null }.toMap(LinkedHashMap())
        return jsonMapper.writeValueAsString(arguments)
    }

    // 원인의 글(SQL)을 에이전트에게 보내지 않으려고 원인을 붙이지 않는다
    private fun failWithoutRecord(
        message: String,
        cause: Exception?,
    ): Nothing {
        log.error(message, cause)
        throw ToolCallException(INTERNAL_ERROR)
    }

    companion object {
        private val log = LoggerFactory.getLogger(McpCallAuditAspect::class.java)
        private const val OK = "OK"
    }
}
