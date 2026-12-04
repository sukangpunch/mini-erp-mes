package com.minierp.core.foundation.support

import com.hivemq.client.mqtt.MqttGlobalPublishFilter
import com.hivemq.client.mqtt.datatypes.MqttQos
import com.hivemq.client.mqtt.mqtt5.Mqtt5BlockingClient
import com.hivemq.client.mqtt.mqtt5.Mqtt5Client
import java.time.Duration
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * 테스트가 설비처럼 브로커에 붙어 retained 를 읽고 지운다.
 * RabbitMQ 는 와일드카드 구독에 retained 를 주지 않으므로 토픽마다 정확한 이름으로 구독한다.
 *
 * 연결 하나를 계속 쓰고 구독만 했다 풀었다 한다. 읽을 때마다 붙었다 끊으면 끊긴 연결의 대기열이 지워지는 순간에
 * 같은 토픽으로 온 발행을 브로커가 거절했다(PUBACK 0x83). core 는 그런 거절을 받으면 잠시 뒤 다시 건다.
 */
object RetainedMessages {

    private val WAIT_EMPTY: Duration = Duration.ofSeconds(1)

    private val client: Mqtt5BlockingClient by lazy {
        Mqtt5Client.builder()
            .identifier("test-reader-${UUID.randomUUID()}")
            .serverHost(BrokerContainerConfiguration.BROKER.host)
            .serverPort(BrokerContainerConfiguration.mqttPort)
            .simpleAuth()
            .username(BrokerContainerConfiguration.USERNAME)
            .password(BrokerContainerConfiguration.PASSWORD.toByteArray())
            .applySimpleAuth()
            .buildBlocking()
            .also { it.connect() }
    }

    /** 그 토픽에 걸린 retained 의 내용. within 안에 오지 않으면 null 이다. 구독한 뒤에 걸린 것도 받는다. */
    @Synchronized
    fun read(
        topic: String,
        within: Duration = WAIT_EMPTY,
    ): String? = client.publishes(MqttGlobalPublishFilter.ALL).use { publishes ->
        client.subscribeWith().topicFilter(topic).qos(MqttQos.AT_LEAST_ONCE).send()
        try {
            // 앞서 구독을 푼 토픽의 것이 늦게 올 수 있어 이 토픽의 것만 받는다
            val deadline = System.nanoTime() + within.toNanos()
            generateSequence { publishes.receive(deadline - System.nanoTime(), TimeUnit.NANOSECONDS).orElse(null) }
                .firstOrNull { it.topic.toString() == topic }
                ?.let { String(it.payloadAsBytes, Charsets.UTF_8) }
        } finally {
            client.unsubscribeWith().topicFilter(topic).send()
        }
    }

    /** 빈 내용의 retained 를 걸어 그 토픽의 retained 를 지운다. */
    @Synchronized
    fun clear(vararg topics: String) {
        topics.forEach { client.publishWith().topic(it).qos(MqttQos.AT_LEAST_ONCE).retain(true).send() }
    }
}
