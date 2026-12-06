package com.minierp.core.foundation.support

import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.test.context.DynamicPropertyRegistrar

/**
 * core 의 AMQP 연결을 실제 브로커(BrokerContainerConfiguration 의 컨테이너)에 붙이고 대기열에서 꺼내 받기 시작하게 한다.
 * 수집기를 브로커째 보는 테스트만 가져온다. 다른 테스트는 꺼내 받지 않는다(src/test/resources/config/application.yml).
 */
@TestConfiguration(proxyBeanMethods = false)
class AmqpBrokerConfiguration {

    @Bean
    fun amqpBrokerProperties(): DynamicPropertyRegistrar = DynamicPropertyRegistrar { registry ->
        registry.add("spring.rabbitmq.host") { BrokerContainerConfiguration.BROKER.host }
        registry.add("spring.rabbitmq.port") { BrokerContainerConfiguration.BROKER.amqpPort }
        registry.add("spring.rabbitmq.username") { BrokerContainerConfiguration.USERNAME }
        registry.add("spring.rabbitmq.password") { BrokerContainerConfiguration.PASSWORD }
        registry.add("spring.rabbitmq.listener.simple.auto-startup") { true }
    }
}
