package com.minierp.core.mcp.support

/** 변경안을 다룬 변경 도구의 응답. 호출 기록에 그 변경안을 잇는다(2026-12-22에 사용자가 정함). */
interface ChangeRequestLinked {
    val changeRequestId: Long
}
