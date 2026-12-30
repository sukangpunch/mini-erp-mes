package com.minierp.core.flow.facade

import com.minierp.core.flow.dto.internal.ConfirmationDetailDto
import com.minierp.core.flow.dto.internal.PlannedLineDto
import com.minierp.core.flow.dto.internal.WakeResultDto
import com.minierp.core.flow.support.PendingConfirmation
import com.minierp.core.erp.shipment.dto.internal.ShortLineDto
import com.minierp.core.gameclock.domain.JobRunStatus
import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.domain.ScheduledJobRun
import com.minierp.core.gameclock.dto.internal.DueJobDto
import com.minierp.core.gameclock.dto.internal.GameClockStatusDto
import com.minierp.core.gameclock.event.PlanFinishedEvent
import com.minierp.core.gameclock.service.GameClockChangeService
import com.minierp.core.gameclock.service.ScheduledJobRunService
import com.minierp.core.gameclock.support.GameClock
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.domain.Shift
import com.minierp.core.master.service.ShiftService
import com.minierp.core.flow.dto.internal.PlanningResultDto
import com.minierp.core.erp.planning.exception.PlanningErrorCode.ALREADY_RUNNING
import com.minierp.core.mes.production.dto.internal.RecalculationResultDto
import com.minierp.core.mes.production.facade.ProductionResultFacade
import com.minierp.core.erp.shipment.dto.internal.ShipmentResultDto
import com.minierp.core.erp.shipment.facade.ShipmentFacade
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import io.mockk.verifyOrder
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import com.minierp.core.mes.collector.infrastructure.CollectorBacklog
import org.springframework.context.ApplicationEventPublisher
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** 경비원이 지나간 경계의 일을 차례로 돌리는지 서비스 없이 확인한다. 정말로 동작하는지는 입구의 통합 테스트(ScheduledJobFacadeTest)가 본다. */
class ScheduledJobFacadeUnitTest {

    private val planningFacade = mockk<PlanningFacade>()
    private val productionResultFacade = mockk<ProductionResultFacade>()
    private val shipmentFacade = mockk<ShipmentFacade>()
    private val scheduledJobRunService = mockk<ScheduledJobRunService>()
    private val gameClockChangeService = mockk<GameClockChangeService>()
    private val shiftService = mockk<ShiftService>()
    private val gameClock = mockk<GameClock>()
    private val collectorBacklog = mockk<CollectorBacklog>()
    private val pendingConfirmation = PendingConfirmation()
    private val applicationEventPublisher = mockk<ApplicationEventPublisher>(relaxed = true)
    private val scheduledJobFacade = ScheduledJobFacade(
        planningFacade,
        productionResultFacade,
        shipmentFacade,
        scheduledJobRunService,
        gameClockChangeService,
        shiftService,
        gameClock,
        collectorBacklog,
        pendingConfirmation,
        applicationEventPublisher,
        PLAN_AT,
        BOUNDARY_WAIT,
    )

    @BeforeEach
    fun `시계, 교대, 기록을 준비한다`() {
        every { gameClock.settleCatchUp() } returns false
        every { gameClock.pauseIfRunning() } returns true
        every { gameClock.resumeIfFree() } just runs
        every { gameClock.beginBoundary() } just runs
        every { gameClock.endBoundary() } just runs
        every { gameClock.status() } returns GameClockStatusDto(REAL, paused = true, speed = 60)
        every { collectorBacklog.awaitDrained(BOUNDARY_WAIT) } returns true
        every { gameClock.realNow() } returns REAL
        every { gameClockChangeService.findStartedAt() } returns at(7, 1, 0, 0)
        every { shiftService.findAll() } returns listOf(Shift(1, "주간", "06:00", "18:00"), Shift(2, "야간", "18:00", "06:00"))
        every { scheduledJobRunService.start(any(), any(), any()) } returns RUN_ID
        every { scheduledJobRunService.finish(any(), any(), any()) } just runs
        every { scheduledJobRunService.fail(any(), any(), any()) } just runs
        every { scheduledJobRunService.waitForConfirmation(any(), any(), any()) } just runs
        every { scheduledJobRunService.findWaiting() } returns null
        every { planningFacade.plan(any()) } returns PlanningResultDto(emptyList(), emptyList(), 0, emptyList())
        every { productionResultFacade.recalculateActive(any()) } returns RecalculationResultDto(0, emptyList())
        every { shipmentFacade.shipDue(any()) } returns ShipmentResultDto(emptyList(), emptyList(), emptyList())
    }

    @Nested
    @DisplayName("wake - 지나간 경계의 일과 매분 실적을 돌린다")
    inner class Wake {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `밀린 경계를 시각 순으로 그 경계의 시각을 넘겨 돌리고 끝으로 매분 실적을 지금으로 돌린다`() {
                // given: CLK-06-1. 계획은 07-02 05:00, 교대 마감과 출하는 07-02 18:00 까지 끝났다. 지금은 07-03 06:10 이다
                lastDone(plan = at(7, 2, 5, 0), shift = at(7, 2, 18, 0))
                every { gameClock.now() } returns at(7, 3, 6, 10)

                // when
                val result = scheduledJobFacade.wake(lastRecalculatedMinute = null)

                // then
                assertThat(result.ran).containsExactly(
                    DueJobDto(JobType.PLAN, at(7, 3, 5, 0)),
                    DueJobDto(JobType.SHIFT_CLOSE, at(7, 3, 6, 0)),
                    DueJobDto(JobType.SHIPMENT, at(7, 3, 6, 0)),
                )
                assertThat(result.failed).isNull()
                assertThat(result.recalculatedMinute).isEqualTo(at(7, 3, 6, 10))
                verifyOrder {
                    planningFacade.plan(at(7, 3, 5, 0))
                    productionResultFacade.recalculateActive(at(7, 3, 6, 0))
                    shipmentFacade.shipDue(at(7, 3, 6, 0))
                    productionResultFacade.recalculateActive(at(7, 3, 6, 10))
                }
                verify(exactly = 3) { scheduledJobRunService.finish(RUN_ID, REAL, any()) }
            }

            @Test
            fun `계획한 줄이 있으면 확인을 기다리는 것으로 적고 시계를 멈춘 채 뒤의 경계를 돌리지 않으며 계획이 끝났다고 알리지 않는다 (CNF-01-1)`() {
                // given: 계획, 교대 마감, 출하가 밀려 있다
                lastDone(plan = at(7, 2, 5, 0), shift = at(7, 2, 18, 0))
                every { gameClock.now() } returns at(7, 3, 6, 10)
                val plan = PlanningResultDto(listOf(PlannedLineDto("SO-1", 1, "F-LH", 100, 0, 100, LocalDate.of(2026, 7, 5), 0)), emptyList(), 0, emptyList())
                every { planningFacade.plan(at(7, 3, 5, 0)) } returns plan

                // when
                val result = scheduledJobFacade.wake(lastRecalculatedMinute = at(7, 3, 6, 9))

                // then: 작업지시는 확인한 뒤에 설비로 간다(CNF-02-1). 매분 실적도 시계가 멈춰 있으니 돌리지 않는다
                val job = DueJobDto(JobType.PLAN, at(7, 3, 5, 0))
                assertThat(result.ran).containsExactly(job)
                assertThat(result.waiting).isEqualTo(job)
                assertThat(result.recalculatedMinute).isEqualTo(at(7, 3, 6, 9))
                assertThat(pendingConfirmation.find(job)).isEqualTo(ConfirmationDetailDto(job, plan, null))
                verify(exactly = 1) { scheduledJobRunService.waitForConfirmation(RUN_ID, REAL, "계획 1줄, 건너뜀 0줄") }
                verify(exactly = 0) { scheduledJobRunService.finish(any(), any(), any()) }
                verify(exactly = 0) { shipmentFacade.shipDue(any()) }
                verify(exactly = 0) { productionResultFacade.recalculateActive(any()) }
                verify(exactly = 0) { applicationEventPublisher.publishEvent(any<Any>()) }
                verify(exactly = 0) { gameClock.resumeIfFree() }
            }

            @Test
            fun `계획이 건너뛴 줄만 있어도 확인을 기다린다`() {
                // given: 계획만 밀려 있다
                lastDone(plan = at(7, 2, 5, 0), shift = at(7, 3, 6, 0))
                every { gameClock.now() } returns at(7, 3, 5, 30)
                every { planningFacade.plan(at(7, 3, 5, 0)) } returns PlanningResultDto(emptyList(), listOf(mockk(relaxed = true)), 0, emptyList())

                // when
                val result = scheduledJobFacade.wake(lastRecalculatedMinute = null)

                // then
                assertThat(result.failed).isNull()
                assertThat(result.waiting).isEqualTo(DueJobDto(JobType.PLAN, at(7, 3, 5, 0)))
                verify(exactly = 1) { scheduledJobRunService.waitForConfirmation(RUN_ID, REAL, "계획 0줄, 건너뜀 1줄") }
            }

            @Test
            fun `계획이 모자란 생산오더를 이어 붙이기만 했어도 확인을 기다린다`() {
                // given: 새 수주 줄은 없고 붙인 것만 있다. 붙이면 그 설비의 작업지시가 다시 잡힌다
                lastDone(plan = at(7, 2, 5, 0), shift = at(7, 3, 6, 0))
                every { gameClock.now() } returns at(7, 3, 5, 30)
                every { planningFacade.plan(at(7, 3, 5, 0)) } returns PlanningResultDto(emptyList(), emptyList(), 0, listOf(mockk(relaxed = true)))

                // when
                val result = scheduledJobFacade.wake(lastRecalculatedMinute = null)

                // then: 사람이 보지 않은 일정이 설비로 가지 않는다(CNF-01, CNF-02)
                assertThat(result.waiting).isEqualTo(DueJobDto(JobType.PLAN, at(7, 3, 5, 0)))
                verify(exactly = 1) { scheduledJobRunService.waitForConfirmation(RUN_ID, REAL, "계획 0줄, 건너뜀 0줄, 이어 붙임 1건") }
                verify(exactly = 0) { applicationEventPublisher.publishEvent(any<Any>()) }
            }

            @Test
            fun `보내거나 못 보낸 줄이 있으면 출하도 확인을 기다린다 (CNF-01-2)`() {
                // given: 교대 마감과 출하만 밀려 있다
                lastDone(plan = at(7, 3, 5, 0), shift = at(7, 2, 18, 0))
                every { gameClock.now() } returns at(7, 3, 6, 10)
                val shipment = ShipmentResultDto(emptyList(), listOf(ShortLineDto("SO-2", 1, 20)), emptyList())
                every { shipmentFacade.shipDue(at(7, 3, 6, 0)) } returns shipment

                // when
                val result = scheduledJobFacade.wake(lastRecalculatedMinute = null)

                // then
                val job = DueJobDto(JobType.SHIPMENT, at(7, 3, 6, 0))
                assertThat(result.waiting).isEqualTo(job)
                assertThat(pendingConfirmation.find(job)).isEqualTo(ConfirmationDetailDto(job, null, shipment))
                verify(exactly = 1) { scheduledJobRunService.finish(RUN_ID, REAL, any()) }
                verify(exactly = 1) { scheduledJobRunService.waitForConfirmation(RUN_ID, REAL, "보냄 0줄, 모자람 1줄, 실패 0줄") }
                verify(exactly = 0) { gameClock.resumeIfFree() }
            }

            @Test
            fun `따라잡는 시계면 할 것이 있어도 기다리지 않고 끝낸다`() {
                // given: 따라잡는 동안에는 멈출 수 없다(CLK-02-3)
                lastDone(plan = at(7, 2, 5, 0), shift = at(7, 3, 6, 0))
                every { gameClock.now() } returns at(7, 3, 5, 30)
                every { gameClock.pauseIfRunning() } returns false
                every { gameClock.status() } returns GameClockStatusDto(at(7, 3, 5, 30), paused = false, speed = 1_000)
                every { planningFacade.plan(at(7, 3, 5, 0)) } returns PlanningResultDto(emptyList(), listOf(mockk(relaxed = true)), 0, emptyList())

                // when
                val result = scheduledJobFacade.wake(lastRecalculatedMinute = null)

                // then
                assertThat(result.waiting).isNull()
                verify(exactly = 1) { scheduledJobRunService.finish(RUN_ID, REAL, "계획 0줄, 건너뜀 1줄") }
                verify(exactly = 1) { applicationEventPublisher.publishEvent(PlanFinishedEvent(at(7, 3, 5, 0))) }
            }

            @Test
            fun `확인을 기다리는 일이 있으면 아무것도 돌리지 않는다 (CNF-04-1)`() {
                // given: 계획 카드가 떠 있다
                every { scheduledJobRunService.findWaiting() } returns
                    ScheduledJobRun(RUN_ID, JobType.PLAN, at(7, 3, 5, 0), JobRunStatus.WAITING, 1, REAL, REAL, "계획 1줄, 건너뜀 0줄")

                // when
                val result = scheduledJobFacade.wake(lastRecalculatedMinute = at(7, 3, 5, 0))

                // then
                assertThat(result).isEqualTo(WakeResultDto(emptyList(), null, at(7, 3, 5, 0), DueJobDto(JobType.PLAN, at(7, 3, 5, 0))))
                verify(exactly = 0) { gameClock.pauseIfRunning() }
                verify(exactly = 0) { scheduledJobRunService.start(any(), any(), any()) }
                verify(exactly = 0) { productionResultFacade.recalculateActive(any()) }
            }

            @Test
            fun `계획을 끝내면 그 경계의 시각으로 계획이 끝났다고 알린다 (PUB-02)`() {
                // given: 계획 하나와 교대 마감, 출하가 밀려 있다
                lastDone(plan = at(7, 2, 5, 0), shift = at(7, 2, 18, 0))
                every { gameClock.now() } returns at(7, 3, 6, 10)

                // when
                scheduledJobFacade.wake(lastRecalculatedMinute = null)

                // then: 작업지시 목록을 거는 쪽이 듣는다. 계획 말고는 알리지 않는다
                verify(exactly = 1) { applicationEventPublisher.publishEvent(PlanFinishedEvent(at(7, 3, 5, 0))) }
                verify(exactly = 1) { applicationEventPublisher.publishEvent(any<Any>()) }
            }

            @Test
            fun `분이 바뀌지 않았으면 매분 실적을 다시 돌리지 않는다`() {
                // given: CLK-07-1. 06:10:20 에 돌았고 지금은 06:10:40 이다. 밀린 경계는 없다
                lastDone(plan = at(7, 3, 5, 0), shift = at(7, 3, 6, 0))
                every { gameClock.now() } returns at(7, 3, 6, 10).plusSeconds(40)

                // when
                val result = scheduledJobFacade.wake(lastRecalculatedMinute = at(7, 3, 6, 10))

                // then
                assertThat(result.recalculatedMinute).isEqualTo(at(7, 3, 6, 10))
                verify(exactly = 0) { productionResultFacade.recalculateActive(any()) }
            }

            @Test
            fun `분이 바뀌었으면 매분 실적을 지금으로 돌린다`() {
                // given: CLK-07-1. 06:10:20 에 돌았고 지금은 06:11:00 이다
                lastDone(plan = at(7, 3, 5, 0), shift = at(7, 3, 6, 0))
                every { gameClock.now() } returns at(7, 3, 6, 11)

                // when
                val result = scheduledJobFacade.wake(lastRecalculatedMinute = at(7, 3, 6, 10))

                // then
                assertThat(result.recalculatedMinute).isEqualTo(at(7, 3, 6, 11))
                verify(exactly = 1) { productionResultFacade.recalculateActive(at(7, 3, 6, 11)) }
            }

            @Test
            fun `경계가 있으면 시계를 멈추고 기록이 다 들어오기를 기다린 뒤 일을 돌리고 다시 켠다 (CNF-06-1)`() {
                // given: 06:00 의 교대 마감과 출하가 밀려 있다
                lastDone(plan = at(7, 3, 5, 0), shift = at(7, 2, 18, 0))
                every { gameClock.now() } returns at(7, 3, 6, 0)

                // when
                scheduledJobFacade.wake(lastRecalculatedMinute = null)

                // then
                verifyOrder {
                    gameClock.beginBoundary()
                    gameClock.pauseIfRunning()
                    collectorBacklog.awaitDrained(BOUNDARY_WAIT)
                    productionResultFacade.recalculateActive(at(7, 3, 6, 0))
                    shipmentFacade.shipDue(at(7, 3, 6, 0))
                    gameClock.endBoundary()
                    gameClock.resumeIfFree()
                }
            }

            @Test
            fun `카드를 띄우고 멈춘 채 두어도 경계의 일이 끝났다고 풀어 둔다 (CNF-03-3)`() {
                // given: 계획한 줄이 있어 확인을 기다리게 된다. 그 뒤로는 기다림(WAITING)이 사람의 조작을 막는다
                lastDone(plan = at(7, 2, 5, 0), shift = at(7, 3, 6, 0))
                every { gameClock.now() } returns at(7, 3, 5, 30)
                every { planningFacade.plan(at(7, 3, 5, 0)) } returns PlanningResultDto(emptyList(), listOf(mockk(relaxed = true)), 0, emptyList())

                // when
                val result = scheduledJobFacade.wake(lastRecalculatedMinute = null)

                // then
                assertThat(result.waiting).isNotNull()
                verify(exactly = 1) { gameClock.endBoundary() }
                verify(exactly = 0) { gameClock.resumeIfFree() }
            }

            @Test
            fun `기다려도 다 들어오지 않으면 그대로 일을 돌린다 (CNF-06-2)`() {
                // given: 대기열이 최대로 기다린 시간 안에 비지 않았다. 늦은 것은 수집기가 정정한다(CNF-07)
                lastDone(plan = at(7, 3, 5, 0), shift = at(7, 2, 18, 0))
                every { gameClock.now() } returns at(7, 3, 6, 0)
                every { collectorBacklog.awaitDrained(BOUNDARY_WAIT) } returns false

                // when
                val result = scheduledJobFacade.wake(lastRecalculatedMinute = null)

                // then
                assertThat(result.ran).hasSize(2)
                verify(exactly = 1) { gameClock.resumeIfFree() }
            }

            @Test
            fun `이미 멈춘 시계면 기다린 뒤 일을 돌리고 다시 켤지는 시계에 맡긴다`() {
                // given: 멈춘 채 다시 켠 core 가 밀린 경계를 돈다. 사람이 멈췄으면 시계가 멈춘 채 두고(CLK-09),
                // 변경안이 붙잡았다가 그새 풀렸으면 시계가 다시 켠다(APV-10)
                lastDone(plan = at(7, 3, 5, 0), shift = at(7, 2, 18, 0))
                every { gameClock.now() } returns at(7, 3, 6, 0)
                every { gameClock.pauseIfRunning() } returns false

                // when
                scheduledJobFacade.wake(lastRecalculatedMinute = null)

                // then
                verify(exactly = 1) { collectorBacklog.awaitDrained(BOUNDARY_WAIT) }
                verify(exactly = 1) { gameClock.resumeIfFree() }
            }

            @Test
            fun `밀린 경계가 없으면 시계를 멈추지도 기다리지도 않는다`() {
                // given
                lastDone(plan = at(7, 3, 5, 0), shift = at(7, 3, 6, 0))
                every { gameClock.now() } returns at(7, 3, 6, 11)

                // when
                scheduledJobFacade.wake(lastRecalculatedMinute = null)

                // then
                verify(exactly = 0) { gameClock.beginBoundary() }
                verify(exactly = 0) { gameClock.pauseIfRunning() }
                verify(exactly = 0) { collectorBacklog.awaitDrained(any()) }
            }

            @Test
            fun `따라잡는 시계가 실제 시각에 닿았는지 먼저 본다`() {
                // given: 밀린 경계는 없다
                lastDone(plan = at(7, 3, 5, 0), shift = at(7, 3, 6, 0))
                every { gameClock.now() } returns at(7, 3, 6, 11)

                // when
                scheduledJobFacade.wake(lastRecalculatedMinute = null)

                // then
                verifyOrder {
                    gameClock.settleCatchUp()
                    gameClock.now()
                }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `한 경계가 실패하면 실패로 적고 뒤의 경계와 매분 실적을 돌리지 않는다`() {
                // given: CLK-08-1. 07-03 05:00 의 계획이 다른 계획이 돌고 있어 물러난다
                lastDone(plan = at(7, 2, 5, 0), shift = at(7, 2, 18, 0))
                every { gameClock.now() } returns at(7, 3, 6, 10)
                every { planningFacade.plan(at(7, 3, 5, 0)) } throws BusinessException(ALREADY_RUNNING)

                // when
                val result = scheduledJobFacade.wake(lastRecalculatedMinute = at(7, 3, 6, 9))

                // then: 매분 실적도 끝난 교대를 마감하므로 돌면 06:00 의 교대가 06:10 에 마감된다
                assertThat(result.ran).isEmpty()
                assertThat(result.failed).isEqualTo(DueJobDto(JobType.PLAN, at(7, 3, 5, 0)))
                assertThat(result.recalculatedMinute).isEqualTo(at(7, 3, 6, 9))
                verify(exactly = 1) { scheduledJobRunService.fail(RUN_ID, REAL, "PLANNING_ALREADY_RUNNING 계획이 이미 실행 중입니다") }
                verify(exactly = 0) { productionResultFacade.recalculateActive(any()) }
                verify(exactly = 0) { shipmentFacade.shipDue(any()) }
                verify(exactly = 0) { applicationEventPublisher.publishEvent(any<Any>()) }
                // 멈춘 시계는 다시 켠다. 다음 깨움이 실패한 경계부터 다시 돈다
                verify(exactly = 1) { gameClock.resumeIfFree() }
            }

            @Test
            fun `업무 오류가 아닌 오류는 실패로 적은 뒤 삼키지 않고 그대로 올린다`() {
                // given: 교대 마감이 DB 오류로 돌지 못했다
                lastDone(plan = at(7, 3, 5, 0), shift = at(7, 2, 18, 0))
                every { gameClock.now() } returns at(7, 3, 6, 10)
                every { productionResultFacade.recalculateActive(at(7, 3, 6, 0)) } throws IllegalStateException("연결이 끊겼다")

                // when & then: 스케줄러가 알리고, 다음 깨움이 이 경계부터 다시 돈다
                assertThatThrownBy { scheduledJobFacade.wake(lastRecalculatedMinute = null) }
                    .isInstanceOf(IllegalStateException::class.java)
                    .hasMessage("연결이 끊겼다")
                verify(exactly = 1) { scheduledJobRunService.fail(RUN_ID, REAL, "연결이 끊겼다") }
                verify(exactly = 0) { shipmentFacade.shipDue(any()) }
                verify(exactly = 1) { gameClock.resumeIfFree() }
            }
        }
    }

    @Nested
    @DisplayName("whileAsleep - 경비원이 쉬는 사이에만 돈다")
    inner class WhileAsleep {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `경비원이 경계의 일을 도는 동안에는 끝나기를 기다렸다가 돈다`() {
                // given: RST-06. 05:00 계획이 기록을 기다리는 중에 초기화가 온다. 비우는 도중의 테이블을 계획이 읽으면 안 된다
                every { gameClock.now() } returns at(7, 3, 5, 30)
                lastDone(plan = at(7, 2, 5, 0), shift = at(7, 3, 6, 0).minusDays(1))
                val waiting = CountDownLatch(1)
                val release = CountDownLatch(1)
                every { collectorBacklog.awaitDrained(BOUNDARY_WAIT) } answers {
                    waiting.countDown()
                    release.await(5, TimeUnit.SECONDS)
                }
                val waker = thread { scheduledJobFacade.wake(null) }
                waiting.await(5, TimeUnit.SECONDS)

                // when: 경비원이 아직 도는 중에 부른다
                val result = CompletableFuture.supplyAsync { scheduledJobFacade.whileAsleep { "비움" } }
                val doneBeforeRelease = runCatching { result.get(300, TimeUnit.MILLISECONDS) }.isSuccess
                release.countDown()

                // then
                assertThat(doneBeforeRelease).isFalse()
                assertThat(result.get(5, TimeUnit.SECONDS)).isEqualTo("비움")
                waker.join()
            }
        }
    }

    private fun lastDone(
        plan: LocalDateTime,
        shift: LocalDateTime,
    ) {
        every { scheduledJobRunService.findJobTypeToLastDoneAt() } returns
            mapOf(JobType.PLAN to plan, JobType.SHIFT_CLOSE to shift, JobType.SHIPMENT to shift)
    }

    companion object {
        private const val RUN_ID = 3L
        private const val PLAN_AT = "05:00"
        private val BOUNDARY_WAIT: Duration = Duration.ofSeconds(10)
        private val REAL: LocalDateTime = LocalDateTime.of(2026, 12, 3, 10, 0)

        private fun at(
            month: Int,
            dayOfMonth: Int,
            hour: Int,
            minute: Int,
        ): LocalDateTime = LocalDateTime.of(2026, month, dayOfMonth, hour, minute)
    }
}
