package com.minierp.core.mes.dispatch.infrastructure

import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.boot.health.contributor.Status

/** 상태 확인의 mqtt 항목이 브로커 연결을 그대로 보이는지 본다(PUB-06-1). */
class MqttHealthIndicatorUnitTest {

    private val mqttRetainedPublisher = mockk<MqttRetainedPublisher>()
    private val mqttHealthIndicator = MqttHealthIndicator(mqttRetainedPublisher)

    @Nested
    @DisplayName("health - 브로커 연결의 상태를 알린다")
    inner class Health {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `붙어 있으면 좋음이다`() {
                // given
                every { mqttRetainedPublisher.isConnected() } returns true

                // when & then
                assertThat(mqttHealthIndicator.health()?.status).isEqualTo(Status.UP)
            }

            @Test
            fun `끊겨 있으면 나쁨이다`() {
                // given
                every { mqttRetainedPublisher.isConnected() } returns false

                // when & then
                assertThat(mqttHealthIndicator.health()?.status).isEqualTo(Status.DOWN)
            }
        }
    }
}
