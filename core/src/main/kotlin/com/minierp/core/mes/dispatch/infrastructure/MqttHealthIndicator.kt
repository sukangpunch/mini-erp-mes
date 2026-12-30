package com.minierp.core.mes.dispatch.infrastructure

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.health.contributor.Health
import org.springframework.boot.health.contributor.HealthIndicator
import org.springframework.stereotype.Component

/**
 * 상태 확인(/actuator/health)의 mqtt 항목. 끊긴 동안 나쁨이다(PUB-06).
 * 나쁨이면 core 전체도 나쁨으로 보인다. 서버에 올릴 때 Compose 의 상태 확인과 함께 다시 본다.
 */
@Component
@ConditionalOnProperty(name = ["minierp.mqtt.enabled"], havingValue = "true")
class MqttHealthIndicator(
    private val mqttRetainedPublisher: MqttRetainedPublisher,
) : HealthIndicator {

    override fun health(): Health =
        if (mqttRetainedPublisher.isConnected()) Health.up().build() else Health.down().withDetail(DETAIL_KEY, DISCONNECTED).build()

    companion object {
        private const val DETAIL_KEY = "broker"
        private const val DISCONNECTED = "끊김"
    }
}
