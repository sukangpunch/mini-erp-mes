package com.minierp.core.mes.dispatch.support

import com.hivemq.client.mqtt.mqtt5.Mqtt5Client
import com.minierp.core.foundation.support.BrokerContainerConfiguration
import com.minierp.core.foundation.support.RetainedMessages
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.event.PlanFinishedEvent
import com.minierp.core.gameclock.fixture.GameClockFixture
import com.minierp.core.gameclock.service.GameClockChangeService
import com.minierp.core.gameclock.service.ScheduledJobRunService
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.dispatch.infrastructure.MqttRetainedPublisher
import com.minierp.core.mes.production.fixture.WorkOrderSeed
import org.assertj.core.api.Assertions.assertThat
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.annotation.Import
import tools.jackson.databind.json.JsonMapper
import java.time.Duration
import java.time.LocalDateTime

/**
 * 신호(시계가 바뀜, 계획이 끝남, 다시 붙음)에서 브로커의 retained 까지를 실제 Oracle 과 브로커로 본다(PUB-01, PUB-02, PUB-05).
 * 창구 직원은 다른 스레드에서 DB 를 읽으므로 준비 데이터를 커밋하고 끝난 뒤에 지운다.
 */
@Import(TestcontainersConfiguration::class, BrokerContainerConfiguration::class)
@SpringBootTest
class DispatchWorkerTest {

    @Autowired
    lateinit var gameClockChangeService: GameClockChangeService

    @Autowired
    lateinit var scheduledJobRunService: ScheduledJobRunService

    @Autowired
    lateinit var mqttRetainedPublisher: MqttRetainedPublisher

    @Autowired
    lateinit var workOrderSeed: WorkOrderSeed

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var gameClockFixture: GameClockFixture

    @Autowired
    lateinit var applicationEventPublisher: ApplicationEventPublisher

    @Autowired
    lateinit var jsonMapper: JsonMapper

    @Value("\${minierp.mqtt.client-id}")
    lateinit var clientId: String

    @BeforeEach
    fun `core 가 브로커에 붙기를 기다리고 앞의 테스트가 남긴 retained 를 지운다`() {
        await().atMost(WAIT).until { mqttRetainedPublisher.isConnected() }
        RetainedMessages.clear(CLOCK_TOPIC, EQ03_TOPIC)
    }

    @AfterEach
    fun `넣은 것을 지운다`() {
        gameClockFixture.시계를_지운다()
        masterFixture.계획과_기준정보를_지운다()
    }

    @Nested
    @DisplayName("신호에서 retained 까지")
    inner class Signals {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `시계를 바꾼 줄이 커밋되면 시계를 건다 (PUB-01-1)`() {
                // when
                gameClockChangeService.record(ClockChangeType.START, at(10, 0), at(10, 0), 288)

                // then
                await().atMost(WAIT).untilAsserted {
                    assertThat(readJson(CLOCK_TOPIC)?.get("base_game")?.asString()).isEqualTo("2026-12-04T10:00:00.000")
                }
            }

            @Test
            fun `계획이 끝났다고 알리면 설비마다 목록을 건다 (PUB-02-1)`() {
                // given
                workOrderSeed.사출_작업지시_둘()
                planFinishedAt(LocalDateTime.of(2026, 11, 24, 5, 0))

                // when
                applicationEventPublisher.publishEvent(PlanFinishedEvent(LocalDateTime.of(2026, 11, 24, 5, 0)))

                // then
                await().atMost(WAIT).untilAsserted { assertThat(readJson(EQ03_TOPIC)?.get("orders")).hasSize(2) }
            }

            @Test
            fun `브로커에 다시 붙으면 시계와 목록을 전부 다시 건다 (PUB-05-1)`() {
                // given: 시계와 목록이 걸린 뒤 지워졌다. 다시 걸렸는지 구분하려고 먼저 지운다(조각 4)
                gameClockChangeService.record(ClockChangeType.START, at(10, 0), at(10, 0), 288)
                workOrderSeed.사출_작업지시_둘()
                planFinishedAt(LocalDateTime.of(2026, 11, 24, 5, 0))
                await().atMost(WAIT).until { RetainedMessages.read(CLOCK_TOPIC) != null }
                RetainedMessages.clear(CLOCK_TOPIC, EQ03_TOPIC)

                // when: 같은 이름으로 다른 연결이 붙어 브로커가 core 의 연결을 끊는다. core 는 스스로 다시 붙는다
                takeOverCoreConnection()

                // then
                await().atMost(WAIT).untilAsserted {
                    assertThat(RetainedMessages.read(CLOCK_TOPIC)).isNotNull()
                    assertThat(readJson(EQ03_TOPIC)?.get("orders")).hasSize(2)
                }
            }
        }
    }

    private fun takeOverCoreConnection() {
        val intruder = Mqtt5Client.builder()
            .identifier(clientId)
            .serverHost(BrokerContainerConfiguration.BROKER.host)
            .serverPort(BrokerContainerConfiguration.mqttPort)
            .simpleAuth()
            .username(BrokerContainerConfiguration.USERNAME)
            .password(BrokerContainerConfiguration.PASSWORD.toByteArray())
            .applySimpleAuth()
            .buildBlocking()
        intruder.connect()
        intruder.disconnect()
    }

    private fun planFinishedAt(dueAt: LocalDateTime) {
        val runId = scheduledJobRunService.start(JobType.PLAN, dueAt, dueAt)
        scheduledJobRunService.finish(runId, dueAt, "계획 2줄, 건너뜀 0줄")
    }

    private fun readJson(topic: String) = RetainedMessages.read(topic)?.let { jsonMapper.readTree(it) }

    private fun at(
        hour: Int,
        minute: Int,
    ): LocalDateTime = LocalDateTime.of(2026, 12, 4, hour, minute)

    companion object {
        private const val CLOCK_TOPIC = "factory/clock"
        private const val EQ03_TOPIC = "factory/eq03/order"
        private val WAIT = Duration.ofSeconds(15)
    }
}
