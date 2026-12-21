package com.minierp.core.mcp.calllog.dto.response

/** 호출 기록의 한 쪽. */
data class McpCallLogPageResponse(
    val items: List<McpCallLogResponse>,
    /** 0 부터 센 쪽 번호 */
    val page: Int,
    val size: Int,
    /** 구간과 도구 이름에 맞는 호출의 수 */
    val total: Long,
)
