package com.minierp.core.mes.sse.controller

import com.minierp.core.mes.sse.domain.StreamEvent
import com.minierp.core.mes.sse.facade.StreamFacade
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.MediaType
import org.springframework.http.codec.ServerSentEvent
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.time.Duration

/**
 * 공장 화면이 붙는 곳. 화면 하나가 연결 하나를 열어 두고 이벤트 이름으로 종류를 가른다(계약의 SSE 절).
 * Flow 를 돌려주면 Spring MVC 가 구독해 SSE 로 내보내고, 화면이 끊으면 구독을 거둔다. Flow 가 끝나면 응답도 끝난다.
 */
@RestController
@RequestMapping("/api/stream")
class StreamController(
    private val streamFacade: StreamFacade,

    @Value("\${minierp.stream.heartbeat-interval}") private val heartbeatInterval: Duration,
) {

    @GetMapping(produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
    fun stream(): Flow<ServerSentEvent<Any>> = channelFlow {
        val heartbeat = launch { sendHeartbeats() }
        streamFacade.stream().collect { send(ServerSentEvent.builder<Any>(it.data).event(it.event.eventName).build()) }

        // 화면이 밀려 소식이 끝났으면 빈 신호도 멈춰 응답을 끝낸다. 브라우저는 다시 붙어 지금 상태부터 받는다(SCR-08)
        heartbeat.cancel()
    }

    // 바뀐 것이 없어도 보내는 빈 신호(SCR-03-2). 본문이 비면 브라우저가 이벤트를 넘기지 않아 빈 객체를 싣는다
    private suspend fun ProducerScope<ServerSentEvent<Any>>.sendHeartbeats() {
        while (true) {
            delay(heartbeatInterval.toMillis())
            send(ServerSentEvent.builder<Any>(emptyMap<String, Any>()).event(StreamEvent.HEARTBEAT.eventName).build())
        }
    }
}
