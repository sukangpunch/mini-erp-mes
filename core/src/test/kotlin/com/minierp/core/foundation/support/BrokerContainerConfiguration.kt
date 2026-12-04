package com.minierp.core.foundation.support

import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.test.context.DynamicPropertyRegistrar
import org.springframework.test.context.DynamicPropertyRegistry
import org.testcontainers.rabbitmq.RabbitMQContainer
import org.testcontainers.utility.DockerImageName
import org.testcontainers.utility.MountableFile
import java.util.UUID

/**
 * 실제 브로커(RabbitMQ 의 MQTT 플러그인)를 띄우고 core 가 거기에 붙게 한다. 시계와 작업지시 목록을 거는 테스트만 가져온다.
 * 테스트 전체가 브로커 하나를 함께 쓴다. retained 는 테스트가 끝나도 남으므로, 읽는 테스트는 먼저 그 토픽을 지운다.
 */
@TestConfiguration(proxyBeanMethods = false)
class BrokerContainerConfiguration {

    @Bean
    fun brokerProperties(): DynamicPropertyRegistrar {
        // 스프링은 설정이 다른 테스트마다 컨텍스트를 살려 둔다. 같은 이름으로 붙으면 브로커가 서로를 끊으므로 컨텍스트마다 다르게 준다.
        // 값을 읽을 때마다 람다가 다시 불리므로 이름은 밖에서 한 번만 만든다
        val clientId = "core-test-${UUID.randomUUID()}"
        return DynamicPropertyRegistrar { registry -> registerBroker(registry, clientId) }
    }

    private fun registerBroker(
        registry: DynamicPropertyRegistry,
        clientId: String,
    ) {
        registry.add("minierp.mqtt.enabled") { true }
        registry.add("minierp.mqtt.client-id") { clientId }
        registry.add("minierp.mqtt.host") { BROKER.host }
        registry.add("minierp.mqtt.port") { BROKER.getMappedPort(MQTT_PORT) }
        registry.add("minierp.mqtt.username") { USERNAME }
        registry.add("minierp.mqtt.password") { PASSWORD }
    }

    companion object {
        const val USERNAME = "mes"
        const val PASSWORD = "broker-test-password"
        private const val MQTT_PORT = 1883

        // infra/docker-compose.yml 과 같은 이미지와 같은 설정 파일을 쓴다. 올릴 때 함께 올린다
        val BROKER: RabbitMQContainer by lazy {
            RabbitMQContainer(DockerImageName.parse("rabbitmq:4.4.1-management"))
                .withAdminUser(USERNAME)
                .withAdminPassword(PASSWORD)
                .withCopyFileToContainer(MountableFile.forHostPath("../infra/rabbitmq/enabled_plugins"), "/etc/rabbitmq/enabled_plugins")
                .withCopyFileToContainer(MountableFile.forHostPath("../infra/rabbitmq/rabbitmq.conf"), "/etc/rabbitmq/conf.d/20-mes.conf")
                .apply { addExposedPort(MQTT_PORT) }
                .also { it.start() }
        }

        val mqttPort: Int get() = BROKER.getMappedPort(MQTT_PORT)
    }
}
