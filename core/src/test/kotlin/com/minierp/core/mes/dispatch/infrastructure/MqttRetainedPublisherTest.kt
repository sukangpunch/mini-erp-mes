package com.minierp.core.mes.dispatch.infrastructure

import com.minierp.core.foundation.support.BrokerContainerConfiguration
import com.minierp.core.foundation.support.RetainedMessages
import org.assertj.core.api.Assertions.assertThat
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.Duration
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

/** core 의 MQTT 연결이 실제 브로커에 붙어 retained 로 거는지 본다. 스프링 없이 만들어 브로커 컨테이너에 붙인다. */
class MqttRetainedPublisherTest {

    private val publishers = mutableListOf<MqttRetainedPublisher>()

    @AfterEach
    fun `연결을 닫는다`() {
        publishers.forEach { it.stop() }
    }

    @Nested
    @DisplayName("start - 브로커에 붙는다")
    inner class Start {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `붙으면 붙었다고 알린다`() {
                // given
                val publisher = publisher(BrokerContainerConfiguration.mqttPort)
                val connectedCount = AtomicInteger()
                publisher.onConnected { connectedCount.incrementAndGet() }

                // when
                publisher.start()

                // then
                await().atMost(WAIT).untilAsserted {
                    assertThat(publisher.isConnected()).isTrue()
                    assertThat(connectedCount.get()).isEqualTo(1)
                }
            }

            @Test
            fun `이미 붙은 뒤에 듣기 시작해도 붙었다고 알린다`() {
                // given
                val publisher = publisher(BrokerContainerConfiguration.mqttPort)
                // 붙은 상태가 된 뒤 알림을 돌리기 전에 끼어들면 두 번 불릴 수 있어, 첫 알림이 끝난 것을 본 뒤에 듣기 시작한다
                val firstListenerCount = AtomicInteger()
                publisher.onConnected { firstListenerCount.incrementAndGet() }
                publisher.start()
                await().atMost(WAIT).until { firstListenerCount.get() == 1 }
                val connectedCount = AtomicInteger()

                // when
                publisher.onConnected { connectedCount.incrementAndGet() }

                // then
                assertThat(connectedCount.get()).isEqualTo(1)
            }

            @Test
            fun `꺼 두면 붙지 않는다`() {
                // given
                val publisher = publisher(BrokerContainerConfiguration.mqttPort, enabled = false)

                // when
                publisher.start()

                // then: 붙을 일이 없다고 알려 걸 것을 쌓지 않게 한다
                assertThat(publisher.isEnabled()).isFalse()
                assertThat(publisher.isConnected()).isFalse()
            }
        }
    }

    @Nested
    @DisplayName("publish - retained 로 건다")
    inner class Publish {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `브로커가 받으면 건 것이 남아 나중에 구독한 쪽도 받는다`() {
                // given
                RetainedMessages.clear(TOPIC)
                val publisher = publisher(BrokerContainerConfiguration.mqttPort)
                publisher.start()
                await().atMost(WAIT).until { publisher.isConnected() }

                // when
                val published = publisher.publish(TOPIC, """{"speed": 288}""".toByteArray())

                // then
                assertThat(published).isTrue()
                assertThat(RetainedMessages.read(TOPIC)).isEqualTo("""{"speed": 288}""")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `브로커에 붙어 있지 않으면 걸지 못했다고 돌려준다`() {
                // given: 아무도 듣지 않는 포트다
                val publisher = publisher(port = 1)
                publisher.start()

                // when & then
                assertThat(publisher.isConnected()).isFalse()
                assertThat(publisher.publish(TOPIC, "{}".toByteArray())).isFalse()
            }
        }
    }

    private fun publisher(
        port: Int,
        enabled: Boolean = true,
    ) = MqttRetainedPublisher(
        enabled,
        // 같은 이름으로 붙으면 브로커가 먼저 붙은 쪽을 끊는다. 스프링이 살려 둔 다른 테스트의 연결과 겹치지 않게 한다
        "publisher-test-${UUID.randomUUID()}",
        BrokerContainerConfiguration.BROKER.host,
        port,
        BrokerContainerConfiguration.USERNAME,
        BrokerContainerConfiguration.PASSWORD,
    ).also { publishers += it }

    companion object {
        private const val TOPIC = "factory/test/retained"
        private val WAIT = Duration.ofSeconds(10)
    }
}
