package com.minierp.core.mes.collector.infrastructure

import com.minierp.core.global.config.CollectorQueueConfig
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.amqp.AmqpConnectException
import org.springframework.amqp.core.AmqpAdmin
import org.springframework.amqp.core.QueueInformation
import org.springframework.amqp.rabbit.listener.MessageListenerContainer
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry
import java.time.Duration

/** 경계에서 사건 대기열이 비기를 기다리는지 브로커 없이 확인한다(CNF-06). */
class CollectorBacklogUnitTest {

    private val amqpAdmin = mockk<AmqpAdmin>()
    private val container = mockk<MessageListenerContainer>()
    private val registry = mockk<RabbitListenerEndpointRegistry>()
    private val collectorBacklog = CollectorBacklog(amqpAdmin, registry)

    @Nested
    @DisplayName("awaitDrained - 사건 대기열이 빌 때까지 최대로 정한 시간만 기다린다")
    inner class AwaitDrained {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `대기열이 비어 있고 최근에 받은 것이 없으면 기다리지 않고 다 들어왔다고 돌려준다`() {
                // given
                listening(true)
                queued(cycle = 0, status = 0)

                // when & then
                assertThat(collectorBacklog.awaitDrained(MAX_WAIT)).isTrue()
            }

            @Test
            fun `꺼내 받는 쪽이 돌지 않으면 기다려도 들어오지 않으므로 바로 다 들어온 것으로 본다`() {
                // given: 테스트와 브로커 없이 띄운 core
                listening(false)

                // when & then
                assertThat(collectorBacklog.awaitDrained(MAX_WAIT)).isTrue()
            }

            @Test
            fun `대기열에 남은 것이 기다리는 사이 빠지면 다 들어왔다고 돌려준다`() {
                // given: 처음 두 번은 사이클이 3건 남아 있다
                listening(true)
                every { amqpAdmin.getQueueInfo(CollectorQueueConfig.CYCLE_QUEUE) } returnsMany
                    listOf(info(CollectorQueueConfig.CYCLE_QUEUE, 3), info(CollectorQueueConfig.CYCLE_QUEUE, 3), info(CollectorQueueConfig.CYCLE_QUEUE, 0))
                every { amqpAdmin.getQueueInfo(CollectorQueueConfig.STATUS_QUEUE) } returns info(CollectorQueueConfig.STATUS_QUEUE, 0)
                every { amqpAdmin.getQueueInfo(CollectorQueueConfig.CHARGE_QUEUE) } returns info(CollectorQueueConfig.CHARGE_QUEUE, 0)

                // when & then
                assertThat(collectorBacklog.awaitDrained(MAX_WAIT)).isTrue()
            }

            @Test
            fun `방금 받은 메시지가 있으면 받아 둔 것을 다 처리하도록 조용해질 때까지 기다린다`() {
                // given: 대기열은 비었지만 꺼내 받는 쪽이 미리 가져간 것을 처리하는 중일 수 있다
                listening(true)
                queued(cycle = 0, status = 0)
                collectorBacklog.markReceived()

                // when
                val startedAt = System.nanoTime()
                val drained = collectorBacklog.awaitDrained(MAX_WAIT)

                // then
                assertThat(drained).isTrue()
                assertThat(Duration.ofNanos(System.nanoTime() - startedAt)).isGreaterThanOrEqualTo(CollectorBacklog.QUIET)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `최대로 기다려도 대기열이 비지 않으면 다 들어오지 않았다고 돌려준다`() {
                // given: CNF-06-2
                listening(true)
                queued(cycle = 3, status = 0)

                // when
                val startedAt = System.nanoTime()
                val drained = collectorBacklog.awaitDrained(SHORT_WAIT)

                // then
                assertThat(drained).isFalse()
                assertThat(Duration.ofNanos(System.nanoTime() - startedAt)).isGreaterThanOrEqualTo(SHORT_WAIT)
            }

            @Test
            fun `사이클과 상태가 비어도 자재 투입이 남아 있으면 다 들어오지 않았다고 돌려준다`() {
                // given: 경계에서 투입 3건이 아직 대기열에 있다
                listening(true)
                queued(cycle = 0, status = 0, charge = 3)

                // when & then
                assertThat(collectorBacklog.awaitDrained(SHORT_WAIT)).isFalse()
            }

            @Test
            fun `브로커에 묻지 못하면 남은 것이 있는 것으로 보고 최대로 기다린다`() {
                // given
                listening(true)
                every { amqpAdmin.getQueueInfo(any()) } throws AmqpConnectException(RuntimeException("연결 끊김"))

                // when & then
                assertThat(collectorBacklog.awaitDrained(SHORT_WAIT)).isFalse()
            }
        }
    }

    private fun listening(running: Boolean) {
        every { container.isRunning } returns running
        every { registry.listenerContainers } returns listOf(container)
    }

    private fun queued(
        cycle: Int,
        status: Int,
        charge: Int = 0,
    ) {
        every { amqpAdmin.getQueueInfo(CollectorQueueConfig.CYCLE_QUEUE) } returns info(CollectorQueueConfig.CYCLE_QUEUE, cycle)
        every { amqpAdmin.getQueueInfo(CollectorQueueConfig.STATUS_QUEUE) } returns info(CollectorQueueConfig.STATUS_QUEUE, status)
        every { amqpAdmin.getQueueInfo(CollectorQueueConfig.CHARGE_QUEUE) } returns info(CollectorQueueConfig.CHARGE_QUEUE, charge)
    }

    companion object {
        private val MAX_WAIT: Duration = Duration.ofSeconds(10)
        private val SHORT_WAIT: Duration = Duration.ofMillis(300)

        private fun info(
            queue: String,
            messageCount: Int,
        ) = QueueInformation(queue, messageCount.toLong(), 1)
    }
}
