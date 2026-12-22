package com.minierp.core.mcp.calllog.domain

import com.minierp.core.global.domain.MirrorsTable
import java.time.LocalDateTime

/** 에이전트가 부른 MCP 도구 하나. 결과는 담지 않고 넘긴 값과 결과 코드만 남긴다. */
@MirrorsTable("mcp_call_log")
data class McpCallLog(
    val mcpCallLogId: Long,
    val toolName: String,
    val userId: Long,
    /** 게임 시각 */
    val calledAt: LocalDateTime,
    val argumentsJson: String,
    /** 성공이면 OK, 실패면 오류 코드 */
    val resultCode: String,
    /** 변경 도구가 다룬 변경안. 조회 도구와 미리보기는 비어 있다 */
    val changeRequestId: Long?,
)
