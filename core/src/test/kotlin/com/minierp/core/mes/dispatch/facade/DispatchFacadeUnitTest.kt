package com.minierp.core.mes.dispatch.facade

import com.minierp.core.mes.dispatch.infrastructure.MqttRetainedPublisher
import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.domain.GameClockChange
import com.minierp.core.gameclock.domain.JobRunStatus
import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.domain.ScheduledJobRun
import com.minierp.core.gameclock.service.GameClockChangeService
import com.minierp.core.gameclock.service.ScheduledJobRunService
import com.minierp.core.master.domain.Equipment
import com.minierp.core.master.domain.WorkingDays
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.master.service.WorkCalendarService
import com.minierp.core.mes.workorder.dto.internal.UnfinishedWorkOrderDto
import com.minierp.core.mes.workorder.service.WorkOrderService
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import tools.jackson.databind.json.JsonMapper
import java.time.LocalDate
import java.time.LocalDateTime

/** 시계와 작업지시 목록을 무엇으로 만들어 어느 토픽에 거는지 서비스와 브로커 없이 확인한다. 정말로 걸리는지는 DispatchFacadeTest 가 본다. */
class DispatchFacadeUnitTest {

    private val gameClockChangeService = mockk<GameClockChangeService>()
    private val scheduledJobRunService = mockk<ScheduledJobRunService>()
    private val equipmentService = mockk<EquipmentService>()
    private val workCalendarService = mockk<WorkCalendarService>()
    private val workOrderService = mockk<WorkOrderService>()
    private val mqttRetainedPublisher = mockk<MqttRetainedPublisher>()
    private val jsonMapper = JsonMapper.builder().build()
    private val dispatchFacade = DispatchFacade(
        gameClockChangeService,
        scheduledJobRunService,
        equipmentService,
        workCalendarService,
        workOrderService,
        mqttRetainedPublisher,
        jsonMapper,
    )

    @BeforeEach
    fun `확인을 기다리는 일은 없다`() {
        every { scheduledJobRunService.findWaiting() } returns null
    }

    @Nested
    @DisplayName("dispatchClock - 게임 시계를 건다")
    inner class DispatchClock {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `저장한 마지막 시계를 factory_clock 에 건다`() {
                // given
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.START, at(10, 0), at(10, 0), 288)
                val payload = slot<ByteArray>()
                every { mqttRetainedPublisher.publish("factory/clock", capture(payload)) } returns true

                // when
                val dispatched = dispatchFacade.dispatchClock()

                // then
                assertThat(dispatched).isTrue()
                assertThat(jsonMapper.readTree(payload.captured)).isEqualTo(
                    jsonMapper.readTree("""{"base_real": "2026-07-03T10:00:00.000", "base_game": "2026-07-03T10:00:00.000", "speed": 288, "paused": false}"""),
                )
            }

            @Test
            fun `시계가 아직 시작하지 않았으면 걸지 않고 할 일을 마친 것으로 돌려준다`() {
                // given
                every { gameClockChangeService.findLatest() } returns null

                // when
                val dispatched = dispatchFacade.dispatchClock()

                // then
                assertThat(dispatched).isTrue()
                verify(exactly = 0) { mqttRetainedPublisher.publish(any(), any()) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `브로커에 걸지 못하면 걸지 못했다고 돌려준다 (PUB-04)`() {
                // given
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.START, at(10, 0), at(10, 0), 288)
                every { mqttRetainedPublisher.publish(any(), any()) } returns false

                // when & then
                assertThat(dispatchFacade.dispatchClock()).isFalse()
            }
        }
    }

    @Nested
    @DisplayName("dispatchOrderLists - 설비마다 작업지시 목록을 건다")
    inner class DispatchOrderLists {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `마지막으로 끝난 계획의 시각으로 등록된 설비마다 목록을 건다 (PUB-02-1)`() {
                // given: 07-03 05:00 의 계획이 끝났다. eq01 에 작업지시 하나, eq02 에는 없다
                planFinished()
                val topicToPayload = capturePublished()

                // when
                val dispatched = dispatchFacade.dispatchOrderLists()

                // then
                assertThat(dispatched).isTrue()
                assertThat(topicToPayload.keys).containsExactly("factory/eq01/order", "factory/eq02/order")
                assertThat(jsonMapper.readTree(topicToPayload.getValue("factory/eq02/order"))).isEqualTo(
                    jsonMapper.readTree(
                        """{"equipment": "eq02", "published_at": "2026-07-03T05:00:00.000", "valid_until": "2026-07-04T06:00:00.000", "orders": []}""",
                    ),
                )
                assertThat(jsonMapper.readTree(topicToPayload.getValue("factory/eq01/order")).get("orders").values().map { it.get("work_order").asString() })
                    .containsExactly("WO-20260703-000007")
            }

            @Test
            fun `찍어도 되는 마지막 시각은 다음 계획이 만들 작업지시가 시작할 수 있는 때다 (PUB-03)`() {
                // given: 계획이 06시 뒤인 07:00 에 돈다면 다음 계획(07-04 07:00)은 07-05 06:00 부터 만든다
                planFinished()
                every { scheduledJobRunService.findJobTypeToLastDoneAt() } returns mapOf(JobType.PLAN to at(7, 0))
                every { workCalendarService.findWorkingDaysAfter(LocalDate.of(2026, 7, 4)) } returns WorkingDays(listOf(LocalDate.of(2026, 7, 5)))
                val topicToPayload = capturePublished()

                // when
                dispatchFacade.dispatchOrderLists()

                // then: 계획과 같은 규칙(작업일의 다음 근무일 06시)으로 센다. 하루 일찍 멈추면 계획과 서로를 기다린다
                assertThat(jsonMapper.readTree(topicToPayload.getValue("factory/eq02/order")).get("valid_until").asString())
                    .isEqualTo("2026-07-05T06:00:00.000")
            }

            @Test
            fun `계획이 확인을 기다리면 걸지 않고 할 일을 마친 것으로 돌려준다 (CNF-02-1)`() {
                // given: 05:00 계획 카드가 떠 있다. 새 작업지시는 확인한 뒤에 건다
                every { scheduledJobRunService.findWaiting() } returns
                    ScheduledJobRun(3, JobType.PLAN, at(5, 0), JobRunStatus.WAITING, 1, at(5, 0), at(5, 0), null)

                // when
                val dispatched = dispatchFacade.dispatchOrderLists()

                // then
                assertThat(dispatched).isTrue()
                verify(exactly = 0) { mqttRetainedPublisher.publish(any(), any()) }
            }

            @Test
            fun `계획이 한 번도 끝나지 않았으면 걸지 않고 할 일을 마친 것으로 돌려준다 (PUB-05-2)`() {
                // given
                every { scheduledJobRunService.findJobTypeToLastDoneAt() } returns mapOf(JobType.SHIFT_CLOSE to at(6, 0))

                // when
                val dispatched = dispatchFacade.dispatchOrderLists()

                // then
                assertThat(dispatched).isTrue()
                verify(exactly = 0) { mqttRetainedPublisher.publish(any(), any()) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `한 설비에 걸지 못해도 나머지 설비에는 걸고 걸지 못했다고 돌려준다 (PUB-04)`() {
                // given
                planFinished()
                every { mqttRetainedPublisher.publish("factory/eq01/order", any()) } returns false
                every { mqttRetainedPublisher.publish("factory/eq02/order", any()) } returns true

                // when
                val dispatched = dispatchFacade.dispatchOrderLists()

                // then
                assertThat(dispatched).isFalse()
                verify(exactly = 1) { mqttRetainedPublisher.publish("factory/eq02/order", any()) }
            }
        }
    }

    @Nested
    @DisplayName("clearOrderLists - 설비마다 걸어 둔 작업지시 목록을 지운다")
    inner class ClearOrderLists {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `등록된 설비마다 빈 내용을 걸어 브로커가 쥔 목록을 지운다 (RST-08)`() {
                // given: 초기화로 작업지시가 모두 사라졌다. 걸어 둔 옛 목록이 남으면 새로 붙는 시뮬레이터가 받는다
                planFinished()
                val published = capturePublished()

                // when
                val cleared = dispatchFacade.clearOrderLists()

                // then: MQTT 는 내용이 빈 retained 를 받으면 쥔 것을 지운다
                assertThat(cleared).isTrue()
                assertThat(published.keys).containsExactly("factory/eq01/order", "factory/eq02/order")
                assertThat(published.values).allSatisfy { assertThat(it).isEmpty() }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `한 설비에 걸지 못하면 걸지 못했다고 돌려준다 (PUB-04)`() {
                // given
                planFinished()
                every { mqttRetainedPublisher.publish("factory/eq01/order", any()) } returns false
                every { mqttRetainedPublisher.publish("factory/eq02/order", any()) } returns true

                // when & then
                assertThat(dispatchFacade.clearOrderLists()).isFalse()
                verify(exactly = 1) { mqttRetainedPublisher.publish("factory/eq02/order", any()) }
            }
        }
    }

    private fun planFinished() {
        every { scheduledJobRunService.findJobTypeToLastDoneAt() } returns mapOf(JobType.PLAN to at(5, 0))
        every { equipmentService.findAll() } returns listOf(Equipment(1, 10, "eq01", "사출기 1", 850), Equipment(2, 10, "eq02", "사출기 2", 850))
        every { workCalendarService.findWorkingDaysAfter(LocalDate.of(2026, 7, 3)) } returns WorkingDays(listOf(LocalDate.of(2026, 7, 4)))
        every { workOrderService.findUnfinished() } returns listOf(
            UnfinishedWorkOrderDto(1, "WO-20260703-000007", "M-SM1-LH", "S-SM1-LH", 700, at(6, 0), at(16, 41), "SO-1", 1),
        )
    }

    private fun capturePublished(): Map<String, ByteArray> {
        val topicToPayload = linkedMapOf<String, ByteArray>()
        every { mqttRetainedPublisher.publish(any(), any()) } answers {
            topicToPayload[firstArg()] = secondArg()
            true
        }
        return topicToPayload
    }

    private fun at(
        hour: Int,
        minute: Int,
    ): LocalDateTime = LocalDateTime.of(2026, 7, 3, hour, minute)
}
