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
 * 버린 화면의 연결은 아직 끊지 않으므로, 그 화면은 새로고침할 때까지 버린 만큼 틀린 색을 보일 수 있다.
 * 사이클을 함께 보내는 다음 이슈에서 번호가 건너뛰면 연결을 끊어 다시 붙게 한다(2026-12-07에 사용자가 정함).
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
