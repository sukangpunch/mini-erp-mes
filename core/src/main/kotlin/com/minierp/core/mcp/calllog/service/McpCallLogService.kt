package com.minierp.core.mcp.calllog.service

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.exception.CommonErrorCode.INVALID_REQUEST
import com.minierp.core.mcp.calllog.domain.McpCallLog
import com.minierp.core.mcp.calllog.dto.response.McpCallLogPageResponse
import com.minierp.core.mcp.calllog.dto.response.McpCallLogResponse
import com.minierp.core.mcp.calllog.mapper.McpCallLogMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDateTime

@Service
class McpCallLogService(
    private val mcpCallLogMapper: McpCallLogMapper,

    private val clock: Clock,
) {

    /** 도구의 트랜잭션과 따로 커밋한다. 도구가 실패해 되돌아가도 기록은 남아야 한다. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    fun record(
        toolName: String,
        userId: Long,
        argumentsJson: String,
        resultCode: String,
    ): McpCallLog {
        val log = McpCallLog(
            mcpCallLogId = mcpCallLogMapper.findNextMcpCallLogId(),
            toolName = toolName,
            userId = userId,
            calledAt = LocalDateTime.now(clock),
            argumentsJson = argumentsJson,
            resultCode = resultCode,
            // 변경 도구가 생기면 그 변경안을 적는다(#190)
            changeRequestId = null,
        )
        mcpCallLogMapper.insertMcpCallLog(log)
        return log
    }

    // 목록과 개수를 두 번에 읽으므로 그 사이에 기록이나 초기화가 커밋돼도 둘이 같은 시점을 보게 한다. Oracle 의 읽기는 이 수준에서도 잠그지 않는다
    @Transactional(readOnly = true, isolation = Isolation.SERIALIZABLE)
    fun getPage(
        from: LocalDateTime,
        to: LocalDateTime,
        toolName: String?,
        page: Int,
        size: Int,
    ): McpCallLogPageResponse {
        if (!from.isBefore(to)) throw BusinessException(INVALID_REQUEST, listOf("to: from 보다 뒤여야 합니다 ($from ~ $to)"))

        return McpCallLogPageResponse(
            items = mcpCallLogMapper.findMcpCallLogs(from, to, toolName, page.toLong() * size, size).map(McpCallLogResponse::from),
            page = page,
            size = size,
            total = mcpCallLogMapper.countMcpCallLogs(from, to, toolName),
        )
    }
}
