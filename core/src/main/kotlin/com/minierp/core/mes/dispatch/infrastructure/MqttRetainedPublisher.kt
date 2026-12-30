package com.minierp.core.mes.dispatch.infrastructure

import com.hivemq.client.mqtt.datatypes.MqttQos
import com.hivemq.client.mqtt.lifecycle.MqttClientDisconnectedContext
import com.hivemq.client.mqtt.lifecycle.MqttDisconnectSource
import com.hivemq.client.mqtt.mqtt5.Mqtt5AsyncClient
import com.hivemq.client.mqtt.mqtt5.Mqtt5Client
import com.hivemq.client.mqtt.mqtt5.message.publish.Mqtt5PublishResult
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.SmartLifecycle
import org.springframework.stereotype.Component
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.math.min

/**
 * core 의 MQTT 연결. 시계와 작업지시 목록을 retained 로 건다.
 * 붙는 것을 기다리지 않고 core 를 띄운다. 처음 붙지 못해도, 붙은 뒤 끊겨도 스스로 다시 붙는다(PUB-04).
 */
@Component
class MqttRetainedPublisher(
    @Value("\${minierp.mqtt.enabled}") private val enabled: Boolean,
    @Value("\${minierp.mqtt.client-id}") clientId: String,
    @Value("\${minierp.mqtt.host}") host: String,
    @Value("\${minierp.mqtt.port}") port: Int,
    @Value("\${minierp.mqtt.username}") username: String,
    @Value("\${minierp.mqtt.password}") password: String,
) : SmartLifecycle {

    private val connectedListeners = CopyOnWriteArrayList<() -> Unit>()

    @Volatile
    private var running = false

    private val client: Mqtt5AsyncClient = Mqtt5Client.builder()
        .identifier(clientId)
        .serverHost(host)
        .serverPort(port)
        .simpleAuth()
        .username(username)
        .password(password.toByteArray())
        .applySimpleAuth()
        .addConnectedListener { _ -> onConnectedToBroker(host, port) }
        .addDisconnectedListener(::reconnectUnlessStopped)
        .buildAsync()

    private fun onConnectedToBroker(
        host: String,
        port: Int,
    ) {
        // 멈춘 뒤에 예약돼 있던 다시 붙기가 성공했으면 바로 끊는다
        if (!running) {
            client.disconnect()
            return
        }
        log.info("브로커에 붙었다: {}:{}", host, port)
        connectedListeners.forEach { it() }
    }

    // 멈춘 연결은 다시 붙지 않는다. 그 밖에는 1초부터 두 배씩 30초까지 늘려 가며 다시 붙는다(PUB-04)
    private fun reconnectUnlessStopped(context: MqttClientDisconnectedContext) {
        if (!running || context.source == MqttDisconnectSource.USER) return
        val reconnector = context.reconnector
        val delaySeconds = min(RECONNECT_MAX_SECONDS, RECONNECT_INITIAL_SECONDS shl min(reconnector.attempts, MAX_DOUBLINGS))
        log.warn("브로커와 끊겼다. {}초 뒤 다시 붙는다: {}", delaySeconds, context.cause.message)
        reconnector.reconnect(true).delay(delaySeconds, TimeUnit.SECONDS)
    }

    /** 붙을 때마다(처음 포함) 부른다. 이미 붙어 있으면 바로 한 번 부른다. */
    fun onConnected(listener: () -> Unit) {
        connectedListeners += listener
        if (isConnected()) listener()
    }

    /** 브로커에 붙게 설정했는가. 꺼 두었으면(테스트) 걸 것을 쌓지 않는다. */
    fun isEnabled(): Boolean = enabled

    fun isConnected(): Boolean = client.state.isConnected

    /** retained 로 걸고 브로커가 받았다고 답할 때까지 기다린다. 붙어 있지 않거나 받지 않으면 false 다(PUB-06). */
    fun publish(
        topic: String,
        payload: ByteArray,
    ): Boolean {
        if (!isConnected()) return false
        return try {
            val result = client.publishWith().topic(topic).qos(MqttQos.AT_LEAST_ONCE).retain(true).payload(payload).send()
                .get(PUBLISH_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            accepted(topic, result)
        } catch (e: ExecutionException) {
            log.warn("걸지 못했다: {} {}", topic, e.cause?.message)
            false
        } catch (e: TimeoutException) {
            log.warn("브로커가 {}초 안에 답하지 않았다: {}", PUBLISH_TIMEOUT_SECONDS, topic)
            false
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            false
        }
    }

    private fun accepted(
        topic: String,
        result: Mqtt5PublishResult,
    ): Boolean {
        val reasonCode = (result as? Mqtt5PublishResult.Mqtt5Qos1Result)?.pubAck?.reasonCode
        if (result.error.isPresent || reasonCode?.isError == true) {
            log.warn("브로커가 받지 않았다: {} {}", topic, result.error.map { it.message }.orElse(reasonCode.toString()))
            return false
        }
        return true
    }

    // 다른 빈이 모두 만들어진 뒤에 붙는다. 붙었다는 알림을 듣는 쪽이 먼저 자리를 잡는다
    override fun start() {
        running = true
        if (!enabled) return
        // 처음 붙지 못한 것도 끊긴 것으로 알려와 위의 다시 붙기가 맡는다
        client.connectWith().cleanStart(true).send()
    }

    override fun stop() {
        running = false
        if (client.state.isConnectedOrReconnect) client.disconnect()
    }

    override fun isRunning(): Boolean = running

    companion object {
        private val log = LoggerFactory.getLogger(MqttRetainedPublisher::class.java)
        private const val RECONNECT_INITIAL_SECONDS = 1L
        private const val RECONNECT_MAX_SECONDS = 30L
        private const val MAX_DOUBLINGS = 5
        private const val PUBLISH_TIMEOUT_SECONDS = 5L
    }
}
