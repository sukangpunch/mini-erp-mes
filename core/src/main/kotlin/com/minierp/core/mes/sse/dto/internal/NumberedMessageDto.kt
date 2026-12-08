package com.minierp.core.mes.sse.dto.internal

/** 보낸 순서대로 번호를 붙인 이벤트. 화면 하나가 받은 번호가 하나씩 오르지 않으면 그 사이를 놓친 것이다(SCR-08). */
data class NumberedMessageDto(
    val seq: Long,
    val message: StreamMessageDto,
)
