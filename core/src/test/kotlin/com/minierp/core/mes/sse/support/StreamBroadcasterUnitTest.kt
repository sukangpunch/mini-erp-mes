package com.minierp.core.mes.sse.support

import com.minierp.core.mes.production.domain.EquipmentStatus
import com.minierp.core.mes.sse.domain.StreamEvent
import com.minierp.core.mes.sse.dto.internal.StreamMessageDto
import com.minierp.core.mes.sse.dto.response.EquipmentStatusResponse
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatCode
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

/** 화면에 보낼 것을 붙은 화면들에 나눠 주는 방송국을 스프링 없이 확인한다. */
class StreamBroadcasterUnitTest {

    private val streamBroadcaster = StreamBroadcaster()

    @Nested
    @DisplayName("subscribe - 붙은 화면 하나가 받을 흐름을 연다")
    inner class Subscribe {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `첫 소식을 먼저 주고 첫 소식을 만드는 사이에 보낸 것도 보낸 순서대로 그 뒤에 준다`(): Unit = runBlocking {
                // given: 첫 소식을 만드는 도중에 둘을 보낸다
                val received = streamBroadcaster.subscribe {
                    streamBroadcaster.publish(message("eq01"))
                    streamBroadcaster.publish(message("eq02"))
                    FIRST
                }

                // when
                val messages = withTimeout(WAIT_MILLIS) { received.take(3).toList() }

                // then
                assertThat(messages).containsExactly(FIRST, message("eq01"), message("eq02"))
            }

            @Test
            fun `화면이 밀려 버린 것이 생기면 흐름이 거기서 끝나 다시 붙게 한다`(): Unit = runBlocking {
                // given: SCR-08-1. 화면이 첫 소식을 받고 멈춘 사이에 쌓아 둘 수 있는 것(256)보다 많이 보낸다
                val received = mutableListOf<StreamMessageDto>()
                val firstTaken = CompletableDeferred<Unit>()
                val resume = CompletableDeferred<Unit>()
                val subscriber = launch(Dispatchers.Default) {
                    streamBroadcaster.subscribe { FIRST }.collect {
                        received += it
                        firstTaken.complete(Unit)
                        resume.await()
                    }
                }
                withTimeout(WAIT_MILLIS) { firstTaken.await() }
                repeat(OVERFLOW) { streamBroadcaster.publish(message("eq01")) }

                // when
                resume.complete(Unit)

                // then: 버려진 것 뒤의 것은 넘기지 않고 끝난다
                withTimeout(WAIT_MILLIS) { subscriber.join() }
                assertThat(received).containsExactly(FIRST)
            }
        }
    }

    @Nested
    @DisplayName("publish - 붙은 화면 모두에 보낸다")
    inner class Publish {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `붙은 화면이 없어도 실패하지 않는다`() {
                // given: 따로 준비할 것이 없다
                // when & then: 상태를 적은 수집기가 화면 때문에 실패하면 안 된다
                assertThatCode { streamBroadcaster.publish(message("eq01")) }.doesNotThrowAnyException()
            }
        }
    }

    private fun message(code: String) =
        StreamMessageDto(StreamEvent.EQUIPMENT_STATUS, EquipmentStatusResponse(code, EquipmentStatus.RUNNING, AT, null))

    companion object {
        private const val WAIT_MILLIS = 5_000L
        private const val OVERFLOW = 300
        private val AT: LocalDateTime = LocalDateTime.of(2026, 11, 24, 14, 20)
        private val FIRST = StreamMessageDto(StreamEvent.HEARTBEAT, emptyMap<String, Any>())
    }
}
