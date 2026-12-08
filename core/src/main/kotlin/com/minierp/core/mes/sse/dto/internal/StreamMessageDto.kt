package com.minierp.core.mes.sse.dto.internal

import com.minierp.core.mes.sse.domain.StreamEvent

/** 화면에 보낼 이벤트 하나. 컨트롤러가 SSE 의 이벤트 이름과 본문으로 옮긴다. */
data class StreamMessageDto(
    val event: StreamEvent,
    val data: Any,
)
