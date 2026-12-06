package com.minierp.core.sse.support

import com.minierp.core.sse.dto.internal.StreamMessageDto
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.springframework.stereotype.Component

/**
 * 화면에 보낼 것을 붙은 화면 모두에 나눠 주는 방송국. 화면은 messages 를 구독하고, 끊기면 구독이 저절로 빠진다.
 * 보내는 쪽(수집기의 스레드)은 화면을 기다리지 않는다. 화면 하나가 256개나 밀리면 오래된 것부터 버린다.
 * 그만큼 밀린 화면은 끊긴 것과 같고, 다시 붙으면 지금 상태로 맞춰진다(SCR-01).
 */
@Component
class StreamBroadcaster {

    private val flow = MutableSharedFlow<StreamMessageDto>(
        extraBufferCapacity = BUFFER,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    val messages: SharedFlow<StreamMessageDto> = flow.asSharedFlow()

    fun publish(message: StreamMessageDto) {
        flow.tryEmit(message)
    }

    companion object {
        // 설비 20대가 한꺼번에 상태를 바꿔도 남는 크기
        private const val BUFFER = 256
    }
}
