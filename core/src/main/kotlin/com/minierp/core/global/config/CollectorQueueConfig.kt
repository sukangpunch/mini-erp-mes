package com.minierp.core.global.config

import org.springframework.amqp.core.Binding
import org.springframework.amqp.core.BindingBuilder
import org.springframework.amqp.core.Declarable
import org.springframework.amqp.core.Declarables
import org.springframework.amqp.core.DirectExchange
import org.springframework.amqp.core.QueueBuilder
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/**
 * 수집기가 꺼내 받는 대기열. core 가 브로커에 붙을 때 만든다(이미 있으면 그대로 쓴다). 모양은 ontology/contracts.md 의 "브로커가 맡는 것"이다.
 * 설비의 MQTT 토픽 factory/eq07/cycle 은 amq.topic 의 라우팅 키 factory.eq07.cycle 이 되어 events.cycle 에 들어온다.
 * 처리하지 못한 메시지는 대기열마다 따로 빼 두는 대기열(events.cycle.dead)로 간다(COL-02, COL-04).
 *
 * 대기열의 설정(디스크 저장, 따로 빼 두는 곳)은 한 번 만든 뒤에 바꿀 수 없다. 바꾸면 core 가 붙을 때 브로커가 거절하므로 대기열을 지우고 다시 만든다.
 */
@Configuration
class CollectorQueueConfig {

    @Bean
    fun collectorDeclarables(): Declarables {
        val deadExchange = DirectExchange(DEAD_EXCHANGE)
        return Declarables(
            deadExchange,
            *eventQueue(CYCLE_QUEUE, CYCLE_ROUTING_KEY, deadExchange),
            *eventQueue(STATUS_QUEUE, STATUS_ROUTING_KEY, deadExchange),
            *eventQueue(CHARGE_QUEUE, CHARGE_ROUTING_KEY, deadExchange),
        )
    }

    private fun eventQueue(
        name: String,
        routingKey: String,
        deadExchange: DirectExchange,
    ): Array<Declarable> {
        val deadName = "$name$DEAD_SUFFIX"
        val queue = QueueBuilder.durable(name).deadLetterExchange(DEAD_EXCHANGE).deadLetterRoutingKey(deadName).build()
        val deadQueue = QueueBuilder.durable(deadName).build()
        // amq.topic 은 브로커가 처음부터 가진 것이라 만들지 않고 잇기만 한다
        val binding = Binding(name, Binding.DestinationType.QUEUE, TOPIC_EXCHANGE, routingKey, null)
        return arrayOf(queue, deadQueue, binding, BindingBuilder.bind(deadQueue).to(deadExchange).with(deadName))
    }

    companion object {
        const val CYCLE_QUEUE = "events.cycle"
        const val STATUS_QUEUE = "events.status"
        const val CHARGE_QUEUE = "events.charge"
        const val DEAD_SUFFIX = ".dead"
        private const val DEAD_EXCHANGE = "events.dead"
        private const val TOPIC_EXCHANGE = "amq.topic"
        private const val CYCLE_ROUTING_KEY = "factory.*.cycle"
        private const val STATUS_ROUTING_KEY = "factory.*.status"
        private const val CHARGE_ROUTING_KEY = "factory.*.charge"
    }
}
