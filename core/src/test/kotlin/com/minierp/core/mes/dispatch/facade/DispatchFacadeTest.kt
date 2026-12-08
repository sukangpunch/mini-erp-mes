package com.minierp.core.mes.dispatch.facade

import com.minierp.core.foundation.support.BrokerContainerConfiguration
import com.minierp.core.foundation.support.RetainedMessages
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.fixture.GameClockFixture
import com.minierp.core.gameclock.service.ScheduledJobRunService
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.production.fixture.WorkOrderSeed
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.mapper.WorkOrderMapper
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.json.JsonMapper
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 시계와 작업지시 목록을 실제 브로커에 retained 로 거는 입구의 통합 테스트(docs/domain/scenarios/mqtt-publish.md).
 * 설비처럼 정확한 토픽으로 구독해 받은 JSON 이 계약(ontology/contracts.md)의 모양인지 본다.
 */
@Import(TestcontainersConfiguration::class, BrokerContainerConfiguration::class)
@SpringBootTest
@Transactional
class DispatchFacadeTest {

    @Autowired
    lateinit var dispatchFacade: DispatchFacade

    @Autowired
    lateinit var scheduledJobRunService: ScheduledJobRunService

    @Autowired
    lateinit var workOrderMapper: WorkOrderMapper

    @Autowired
    lateinit var workOrderSeed: WorkOrderSeed

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var gameClockFixture: GameClockFixture

    @Autowired
    lateinit var jsonMapper: JsonMapper

    @BeforeEach
    fun `앞의 테스트가 남긴 retained 를 지운다`() {
        RetainedMessages.clear(CLOCK_TOPIC, EQ03_TOPIC, EQ07_TOPIC)
    }

    @Nested
    @DisplayName("dispatchOrderLists - 설비마다 작업지시 목록을 건다")
    inner class DispatchOrderLists {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `계획이 끝났으면 등록된 모든 설비에 끝나지 않은 작업지시를 시작 시각 순으로 건다 (PUB-02-1, PUB-02-2, PUB-03-1)`() {
                // given: eq03 에 11-24 작업일의 작업지시 둘(앞의 것은 도는 중), eq07 에는 없다. 11-24 05:00 의 계획이 끝났다
                val (first, second) = workOrderSeed.사출_작업지시_둘()
                workOrderMapper.updateStatus(first.workOrderId, WorkOrderStatus.RELEASED, WorkOrderStatus.RUNNING)
                masterFixture.사출기("eq07")
                masterFixture.근무_달력(LocalDate.of(2026, 11, 25), LocalDate.of(2026, 11, 25))
                planFinishedAt(LocalDateTime.of(2026, 11, 24, 5, 0))

                // when
                val dispatched = dispatchFacade.dispatchOrderLists()

                // then: 발행 시각은 계획의 시각, 찍어도 되는 마지막 시각은 다음 근무일 06:00 이다
                assertThat(dispatched).isTrue()
                assertThat(readJson(EQ03_TOPIC)).isEqualTo(
                    json(
                        """
                        {"equipment": "eq03", "published_at": "2026-11-24T05:00:00.000", "valid_until": "2026-11-25T06:00:00.000",
                         "orders": [
                           {"work_order": "WO-20261124-${first.workOrderId}", "mold": "M-01", "item": "S-LH", "qty": 104,
                            "start_at": "2026-11-24T06:00:00.000", "end_at": "2026-11-24T12:00:00.000"},
                           {"work_order": "WO-20261124-${second.workOrderId}", "mold": "M-01", "item": "S-LH", "qty": 104,
                            "start_at": "2026-11-24T12:00:00.000", "end_at": "2026-11-24T18:00:00.000"}]}
                        """,
                    ),
                )
                assertThat(readJson(EQ07_TOPIC)).isEqualTo(
                    json(
                        """
                        {"equipment": "eq07", "published_at": "2026-11-24T05:00:00.000", "valid_until": "2026-11-25T06:00:00.000",
                         "orders": []}
                        """,
                    ),
                )
            }

            @Test
            fun `끝난 작업지시는 목록에서 빠진다 (PUB-05-1)`() {
                // given: 앞의 작업지시는 교대 마감으로 끝났다
                val (first, second) = workOrderSeed.사출_작업지시_둘()
                workOrderMapper.updateStatus(first.workOrderId, WorkOrderStatus.RELEASED, WorkOrderStatus.CLOSED)
                planFinishedAt(LocalDateTime.of(2026, 11, 24, 5, 0))

                // when
                dispatchFacade.dispatchOrderLists()

                // then
                assertThat(readJson(EQ03_TOPIC)?.get("orders")?.values().orEmpty().map { it.get("work_order").asString() })
                    .containsExactly("WO-20261124-${second.workOrderId}")
            }

            @Test
            fun `계획이 한 번도 끝나지 않았으면 목록을 걸지 않는다 (PUB-05-2)`() {
                // given: 작업지시는 있지만 끝난 계획이 없다
                workOrderSeed.사출_작업지시_둘()

                // when
                val dispatched = dispatchFacade.dispatchOrderLists()

                // then
                assertThat(dispatched).isTrue()
                assertThat(RetainedMessages.read(EQ03_TOPIC)).isNull()
            }
        }
    }

    @Nested
    @DisplayName("dispatchClock - 게임 시계를 건다")
    inner class DispatchClock {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `저장한 마지막 시계의 기준과 배속을 건다 (PUB-01-1)`() {
                // given: 실제 12-04 10:00 에 배속 288 로 시작했다
                gameClockFixture.시계(ClockChangeType.START, at(10, 0), at(10, 0), 288)

                // when
                val dispatched = dispatchFacade.dispatchClock()

                // then
                assertThat(dispatched).isTrue()
                assertThat(readJson(CLOCK_TOPIC)).isEqualTo(
                    json("""{"base_real": "2026-12-04T10:00:00.000", "base_game": "2026-12-04T10:00:00.000", "speed": 288, "paused": false}"""),
                )
            }

            @Test
            fun `멈췄으면 멈춘 순간의 게임 시각과 멈춤을 건다 (PUB-01-3)`() {
                // given: 실제 10:01 에 멈췄다. 게임은 14:48 이다
                gameClockFixture.시계(ClockChangeType.START, at(10, 0), at(10, 0), 288)
                gameClockFixture.시계(ClockChangeType.PAUSE, at(10, 1), at(14, 48), 288)

                // when
                dispatchFacade.dispatchClock()

                // then
                assertThat(readJson(CLOCK_TOPIC)).isEqualTo(
                    json("""{"base_real": "2026-12-04T10:01:00.000", "base_game": "2026-12-04T14:48:00.000", "speed": 288, "paused": true}"""),
                )
            }

            @Test
            fun `시계가 아직 시작하지 않았으면 걸지 않는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val dispatched = dispatchFacade.dispatchClock()

                // then
                assertThat(dispatched).isTrue()
                assertThat(RetainedMessages.read(CLOCK_TOPIC)).isNull()
            }
        }
    }

    private fun planFinishedAt(dueAt: LocalDateTime) {
        val runId = scheduledJobRunService.start(JobType.PLAN, dueAt, dueAt)
        scheduledJobRunService.finish(runId, dueAt, "계획 2줄, 건너뜀 0줄")
    }

    private fun readJson(topic: String) = RetainedMessages.read(topic, WAIT)?.let { jsonMapper.readTree(it) }

    private fun json(text: String) = jsonMapper.readTree(text)

    private fun at(
        hour: Int,
        minute: Int,
    ): LocalDateTime = LocalDateTime.of(2026, 12, 4, hour, minute)

    companion object {
        private const val CLOCK_TOPIC = "factory/clock"
        private const val EQ03_TOPIC = "factory/eq03/order"
        private const val EQ07_TOPIC = "factory/eq07/order"
        private val WAIT = Duration.ofSeconds(5)
    }
}
