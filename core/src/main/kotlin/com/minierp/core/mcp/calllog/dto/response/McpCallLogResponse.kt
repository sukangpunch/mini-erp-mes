package com.minierp.core.mcp.calllog.dto.response

import com.fasterxml.jackson.annotation.JsonRawValue
import com.minierp.core.mcp.calllog.domain.McpCallLog
import java.time.LocalDateTime

/** 호출 하나. 넘긴 값은 글자가 아니라 JSON 그대로 내보낸다. DB 가 JSON 인지 검사한 값이다(ck_mcp_call_log_arguments_json) */
data class McpCallLogResponse(
    val mcpCallLogId: Long,
    val toolName: String,
    val userId: Long,
    /** 게임 시각 */
    val calledAt: LocalDateTime,
    @get:JsonRawValue
    val arguments: String,
    /** 성공이면 OK, 실패면 오류 코드 */
    val resultCode: String,
) {
    companion object {
        fun from(log: McpCallLog) = McpCallLogResponse(
            mcpCallLogId = log.mcpCallLogId,
            toolName = log.toolName,
            userId = log.userId,
            calledAt = log.calledAt,
            arguments = log.argumentsJson,
            resultCode = log.resultCode,
        )
    }
}
