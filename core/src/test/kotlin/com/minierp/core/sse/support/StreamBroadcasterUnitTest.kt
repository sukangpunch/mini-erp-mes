package com.minierp.core.sse.support

import com.minierp.core.production.domain.EquipmentStatus
import com.minierp.core.sse.domain.StreamEvent
import com.minierp.core.sse.dto.internal.StreamMessageDto
import com.minierp.core.sse.dto.response.EquipmentStatusResponse
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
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
    @DisplayName("publish - 붙은 화면 모두에 보낸다")
    inner class Publish {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `붙은 화면은 보낸 순서대로 받는다`(): Unit = runBlocking {
                // given: 듣기 시작하자마자 둘을 보낸다
                val received = streamBroadcaster.messages.onSubscription {
                    streamBroadcaster.publish(message("eq01"))
                    streamBroadcaster.publish(message("eq02"))
                }

                // when
                val messages = withTimeout(WAIT_MILLIS) { received.take(2).toList() }

                // then
                assertThat(messages).containsExactly(message("eq01"), message("eq02"))
            }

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
        private val AT: LocalDateTime = LocalDateTime.of(2026, 11, 24, 14, 20)
    }
}
