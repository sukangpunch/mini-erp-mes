package com.minierp.core.mcp.support

import com.minierp.core.global.exception.CommonErrorCode.INTERNAL_ERROR
import com.minierp.core.mcp.calllog.service.McpCallLogService
import org.aspectj.lang.ProceedingJoinPoint
import org.aspectj.lang.annotation.Around
import org.aspectj.lang.annotation.Aspect
import org.aspectj.lang.reflect.MethodSignature
import org.slf4j.LoggerFactory
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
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

    private val jsonMapper: JsonMapper,
) {

    @Around("@annotation(tool)")
    fun record(
        joinPoint: ProceedingJoinPoint,
        tool: McpTool,
    ): Any? {
        val userId = callerId() ?: failWithoutRecord("JWT 의 사용자를 찾지 못해 도구를 부르지 않았다: ${tool.name}", null)
        val argumentsJson = argumentsOf(joinPoint)

        val outcome = runCatching { joinPoint.proceed() }
        val resultCode = outcome.exceptionOrNull()?.let { (it as? ToolCallException)?.errorCode ?: INTERNAL_ERROR }?.code ?: OK

        try {
            mcpCallLogService.record(tool.name, userId, argumentsJson, resultCode)
        } catch (e: Exception) {
            failWithoutRecord("호출 기록을 남기지 못했다: ${tool.name}", e)
        }
        return outcome.getOrThrow()
    }

    // /mcp 는 보안 설정이 JWT 를 검사한 뒤에만 닿는다. 사용자 번호는 JWT 의 sub 에 있다
    private fun callerId(): Long? =
        (SecurityContextHolder.getContext().authentication as? JwtAuthenticationToken)?.token?.subject?.toLongOrNull()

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
