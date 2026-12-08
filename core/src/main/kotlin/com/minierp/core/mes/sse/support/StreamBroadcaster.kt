package com.minierp.core.mes.sse.support

import com.minierp.core.mes.sse.dto.internal.NumberedMessageDto
import com.minierp.core.mes.sse.dto.internal.StreamMessageDto
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.flow.transformWhile
import org.springframework.stereotype.Component

/**
 * 화면에 보낼 것을 붙은 화면 모두에 나눠 주는 방송국. 화면은 subscribe 로 붙고, 끊기면 구독이 저절로 빠진다.
 * 보내는 쪽(수집기와 경비원의 스레드)은 화면을 기다리지 않는다. 화면 하나가 256개나 밀리면 오래된 것부터 버린다.
 * 버린 화면은 틀린 그림을 이어 그리지 않게 흐름을 끝내 다시 붙게 한다(SCR-08, 2026-12-07에 사용자가 정함).
 */
@Component
class StreamBroadcaster {

    private val shared = MutableSharedFlow<NumberedMessageDto>(
        extraBufferCapacity = BUFFER,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private var lastSeq = 0L

    /**
     * 붙은 화면 하나가 받을 흐름. 듣기 시작한 뒤에 first 를 만들어 먼저 주고 이어서 보낸 것을 보낸 순서대로 준다(SCR-01-3).
     * 받은 번호가 건너뛰면 버린 것이 있으므로 거기서 끝난다.
     */
    fun subscribe(first: suspend () -> StreamMessageDto): Flow<StreamMessageDto> = flow {
        var lastReceived = 0L
        val numbered = shared.onSubscription {
            // 듣기 시작한 순간까지 보낸 것은 first 가 담고 있으므로 그 번호부터 센다
            lastReceived = lastPublishedSeq()
            emit(NumberedMessageDto(lastReceived, first()))
        }
        emitAll(
            numbered.transformWhile {
                val missed = it.seq > lastReceived + 1
                if (!missed) {
                    // 듣기 시작한 순간과 겹쳐 보낸 것은 기준보다 작은 번호로 올 수 있다
                    lastReceived = maxOf(lastReceived, it.seq)
                    emit(it.message)
                }
                !missed
            },
        )
    }

    @Synchronized
    private fun lastPublishedSeq(): Long = lastSeq

    // 번호를 매기는 것과 내보내는 것을 한 번에 해 번호의 순서가 내보낸 순서와 같게 한다
    @Synchronized
    fun publish(message: StreamMessageDto) {
        lastSeq++
        shared.tryEmit(NumberedMessageDto(lastSeq, message))
    }

    companion object {
        // 설비 20대가 한꺼번에 상태를 바꿔도 남는 크기
        private const val BUFFER = 256
    }
}
