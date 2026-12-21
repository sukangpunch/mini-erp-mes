package com.minierp.core.mcp.calllog.mapper

import com.minierp.core.mcp.calllog.domain.McpCallLog
import org.apache.ibatis.annotations.Mapper
import java.time.LocalDateTime

@Mapper
interface McpCallLogMapper {

    /** 기록 번호를 시퀀스에서 먼저 받는다. */
    fun findNextMcpCallLogId(): Long

    fun insertMcpCallLog(log: McpCallLog)

    /** 게임 시각의 구간(from 포함, to 미포함)에서 최근에 부른 것부터 한 쪽. 도구 이름이 null 이면 모든 도구다. */
    fun findMcpCallLogs(
        from: LocalDateTime,
        to: LocalDateTime,
        toolName: String?,
        offset: Long,
        size: Int,
    ): List<McpCallLog>

    fun countMcpCallLogs(
        from: LocalDateTime,
        to: LocalDateTime,
        toolName: String?,
    ): Long
}
