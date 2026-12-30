package com.minierp.core.mes.collector.infrastructure

import com.minierp.core.global.config.CollectorQueueConfig
import org.slf4j.LoggerFactory
import org.springframework.amqp.AmqpException
import org.springframework.amqp.core.AmqpAdmin
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry
import org.springframework.stereotype.Component
import java.time.Duration

/**
 * 사건 대기열에 아직 적지 못한 메시지가 남았는지 본다. 경계의 일이 그 시각까지의 기록을 다 받은 뒤에 돌게 한다(CNF-06).
 * 대기열의 수는 꺼내 받는 쪽이 미리 가져간 것을 세지 않으므로, 마지막으로 받은 뒤 잠깐 조용해야 다 들어온 것으로 본다.
 */
@Component
class CollectorBacklog(
    private val amqpAdmin: AmqpAdmin,
    private val rabbitListenerEndpointRegistry: RabbitListenerEndpointRegistry,
) {

    // 마지막으로 메시지를 받은 실제 시각(System.nanoTime). 받은 적이 없으면 null 이다
    @Volatile
    private var lastReceivedNanos: Long? = null

    /** 꺼내 받는 쪽이 메시지를 받을 때마다 부른다. */
    fun markReceived() {
        lastReceivedNanos = System.nanoTime()
    }

    /** 대기열이 비고 조용해질 때까지 최대 maxWait 동안 기다린다. 다 들어왔으면 true, 시간이 다 됐으면 false 다. */
    fun awaitDrained(maxWait: Duration): Boolean {
        val deadline = System.nanoTime() + maxWait.toNanos()
        while (!isDrained()) {
            if (System.nanoTime() >= deadline) return false
            Thread.sleep(POLL.toMillis())
        }
        return true
    }

    private fun isDrained(): Boolean {
        // 꺼내 받지 않는 core(테스트, 브로커 없이 띄움)는 기다려도 들어오지 않는다
        if (rabbitListenerEndpointRegistry.listenerContainers.none { it.isRunning }) return true
        if (hasQueued()) return false
        val last = lastReceivedNanos ?: return true
        return System.nanoTime() - last >= QUIET.toNanos()
    }

    // 브로커에 묻지 못하면 남은 것이 있는 것으로 보고 최대로 기다린다
    private fun hasQueued(): Boolean = try {
        QUEUES.any { (amqpAdmin.getQueueInfo(it)?.messageCount ?: 0) > 0 }
    } catch (e: AmqpException) {
        log.warn("사건 대기열의 수를 묻지 못했다: {}", e.message)
        true
    }

    companion object {
        private val log = LoggerFactory.getLogger(CollectorBacklog::class.java)
        private val QUEUES = listOf(CollectorQueueConfig.CYCLE_QUEUE, CollectorQueueConfig.STATUS_QUEUE, CollectorQueueConfig.CHARGE_QUEUE)
        private val POLL: Duration = Duration.ofMillis(100)

        /** 마지막으로 받은 뒤 이만큼 조용하면 미리 가져간 것까지 다 처리한 것으로 본다. 사건 하나는 실제 1초 안에 적힌다(2026-12-06에 잼). */
        val QUIET: Duration = Duration.ofMillis(500)
    }
}
