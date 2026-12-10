package com.minierp.core.flow.facade

import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.dto.internal.DueJobDto
import com.minierp.core.flow.dto.internal.ConfirmationDetailDto
import com.minierp.core.flow.dto.internal.PlanningResultDto
import com.minierp.core.flow.dto.internal.WakeResultDto
import com.minierp.core.flow.support.PendingConfirmation
import com.minierp.core.erp.shipment.dto.internal.ShipmentResultDto
import com.minierp.core.gameclock.event.PlanFinishedEvent
import com.minierp.core.gameclock.policy.JobBoundaryCalculator
import com.minierp.core.gameclock.service.GameClockChangeService
import com.minierp.core.gameclock.service.ScheduledJobRunService
import com.minierp.core.gameclock.support.GameClock
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.stereotype.Facade
import com.minierp.core.master.service.ShiftService
import com.minierp.core.mes.production.facade.ProductionResultFacade
import com.minierp.core.erp.shipment.facade.ShipmentFacade
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import com.minierp.core.mes.collector.support.CollectorBacklog
import org.springframework.context.ApplicationEventPublisher
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * 경비원. 게임 시계를 보고 지나간 경계의 일(계획, 교대 마감, 출하)을 시각 순으로 한 번씩 돌리고, 끝으로 매분 실적을 돌린다(CLK-04 ~ CLK-08).
 * 평소의 일과 core 가 꺼져 있었거나 배속이 커서 밀린 일이 같은 길로 돈다.
 */
// 여기에 @Transactional 을 붙이지 않는다. 일마다 자기 트랜잭션으로 커밋하고, 실패한 일만 실패로 남아야 한다
@Facade
class ScheduledJobFacade(
    private val planningFacade: PlanningFacade,
    private val productionResultFacade: ProductionResultFacade,
    private val shipmentFacade: ShipmentFacade,

    private val scheduledJobRunService: ScheduledJobRunService,
    private val gameClockChangeService: GameClockChangeService,
    private val shiftService: ShiftService,

    private val gameClock: GameClock,
    private val collectorBacklog: CollectorBacklog,
    private val pendingConfirmation: PendingConfirmation,

    private val applicationEventPublisher: ApplicationEventPublisher,
    @Value("\${minierp.clock.plan-at}") planAt: String,
    @Value("\${minierp.clock.boundary-wait}") private val boundaryWait: Duration,
) {

    private val planAt: LocalTime = LocalTime.parse(planAt)

    // 깨움과 초기화가 겹치지 않게 한다. 비우는 도중의 테이블을 경계의 일이 읽으면 안 된다(RST-06)
    private val wakeLock = ReentrantLock()

    /** 경비원이 쉬는 사이에 block 을 돌린다. 깨어 있으면 그 깨움이 끝나기를 기다린다. */
    fun <T> whileAsleep(block: () -> T): T = wakeLock.withLock(block)

    /** lastRecalculatedMinute 는 앞의 깨움이 돌려준 recalculatedMinute 다. 처음이면 null 이다. */
    fun wake(lastRecalculatedMinute: LocalDateTime?): WakeResultDto = wakeLock.withLock { wakeOnce(lastRecalculatedMinute) }

    private fun wakeOnce(lastRecalculatedMinute: LocalDateTime?): WakeResultDto {
        // 사람이 확인할 때까지 멈춰 있다. 저절로 넘어가지 않는다(CNF-04)
        scheduledJobRunService.findWaiting()?.let {
            return WakeResultDto(emptyList(), failed = null, recalculatedMinute = lastRecalculatedMinute, waiting = DueJobDto(it.jobType, it.dueAt))
        }

        gameClock.settleCatchUp()
        val now = gameClock.now()
        val startedAt = checkNotNull(gameClockChangeService.findStartedAt()) { "지금을 읽었는데 시계를 시작한 줄이 없다" }
        // 교대가 끝나는 시각이 교대 마감과 출하의 경계다(CLK-05)
        val shiftEnds = shiftService.findAll().map { LocalTime.parse(it.endTime) }
        val dueJobs = JobBoundaryCalculator.dueJobs(scheduledJobRunService.findJobTypeToLastDoneAt(), startedAt, now, planAt, shiftEnds)

        val ran = mutableListOf<DueJobDto>()
        if (dueJobs.isNotEmpty()) {
            // 도는 동안 사람이 시계를 켜거나 멈추거나 수주를 넣지 못하게 한다. 카드가 뜬 뒤로는 기다림이 막는다(CNF-03-3)
            gameClock.beginBoundary()
            // 시계를 멈춰 시뮬레이터가 더 찍지 않게 하고, 그 시각까지의 기록이 다 들어온 뒤에 돈다(CNF-06)
            val pausedHere = gameClock.pauseIfRunning()
            // 따라잡는 시계는 멈출 수 없으므로 카드를 띄우지 않는다(CLK-02-3)
            val canWait = pausedHere || gameClock.status().paused
            var waiting = false
            try {
                collectorBacklog.awaitDrained(boundaryWait)
                for (job in dueJobs) {
                    when (run(job, canWait)) {
                        // 실패한 경계 뒤는 돌지 않는다. 매분 실적도 끝난 교대를 마감하므로 함께 멈춘다(CLK-08)
                        JobOutcome.FAILED -> return WakeResultDto(ran, failed = job, recalculatedMinute = lastRecalculatedMinute)
                        // 확인할 때까지 시계를 멈춘 채 두고 뒤의 경계도 돌지 않는다(CNF-01)
                        JobOutcome.WAITING -> {
                            waiting = true
                            return WakeResultDto(ran + job, failed = null, recalculatedMinute = lastRecalculatedMinute, waiting = job)
                        }
                        JobOutcome.DONE -> ran += job
                    }
                }
            } finally {
                try {
                    // 사람이 멈춰 둔 시계는 사람이 켠다
                    if (pausedHere && !waiting) gameClock.resume()
                } finally {
                    gameClock.endBoundary()
                }
            }
        }

        // 매분 실적은 처음부터 다시 세므로 분이 바뀌었을 때 지금으로 한 번만 돈다(CLK-07)
        val minute = now.truncatedTo(ChronoUnit.MINUTES)
        if (minute != lastRecalculatedMinute) productionResultFacade.recalculateActive(now)
        return WakeResultDto(ran, failed = null, recalculatedMinute = minute)
    }

    // 일에게 지금 대신 경계의 시각을 준다. 늦게 돌아도 그 시각에 한 것처럼 기록이 남는다(CLK-06)
    private fun run(
        job: DueJobDto,
        canWait: Boolean,
    ): JobOutcome {
        val runId = scheduledJobRunService.start(job.jobType, job.dueAt, gameClock.realNow())
        val done = try {
            when (job.jobType) {
                JobType.PLAN -> planningFacade.plan(job.dueAt).let {
                    // 이어 붙이면 그 설비의 작업지시가 다시 잡히므로 그것만 있어도 카드를 띄운다
                    val appended = if (it.appended.isEmpty()) "" else ", 이어 붙임 ${it.appended.size}건"
                    val hasLines = it.planned.isNotEmpty() || it.skipped.isNotEmpty() || it.appended.isNotEmpty()
                    DoneJob("계획 ${it.planned.size}줄, 건너뜀 ${it.skipped.size}줄$appended", detailOrNull(job, hasLines, it, null))
                }
                JobType.SHIFT_CLOSE -> productionResultFacade.recalculateActive(job.dueAt)
                    .let { DoneJob("다시 계산 ${it.recalculatedCount}건, 실패 ${it.failed.size}건", null) }
                JobType.SHIPMENT -> shipmentFacade.shipDue(job.dueAt).let {
                    val hasLines = it.shipped.isNotEmpty() || it.short.isNotEmpty() || it.failed.isNotEmpty()
                    DoneJob("보냄 ${it.shipped.size}줄, 모자람 ${it.short.size}줄, 실패 ${it.failed.size}줄", detailOrNull(job, hasLines, null, it))
                }
            }
        } catch (e: BusinessException) {
            // 일 자체가 업무 규칙으로 물러났다(계획이 이미 실행 중 등). 실패로 남기고 이 깨움을 멈추며, 다음에 깨어나면 이 경계부터 다시 돈다
            log.warn("경계의 일이 물러났다: {} {} {}", job.jobType, job.dueAt, e.errorCode.code)
            scheduledJobRunService.fail(runId, gameClock.realNow(), "${e.errorCode.code} ${e.errorCode.message}")
            return JobOutcome.FAILED
        } catch (e: RuntimeException) {
            // 업무 오류가 아닌 것은 삼키지 않는다. 실패로 남긴 뒤 그대로 올려 스케줄러가 알리게 하고, 다음 깨움이 이 경계부터 다시 돈다
            scheduledJobRunService.fail(runId, gameClock.realNow(), e.message ?: e.javaClass.simpleName)
            throw e
        }

        // 계획은 해 두되 작업지시는 확인한 뒤에 설비로 보낸다. 계획이 끝났다는 알림은 확인할 때 낸다(CNF-01, CNF-02)
        if (canWait && done.detail != null) {
            pendingConfirmation.hold(done.detail)
            scheduledJobRunService.waitForConfirmation(runId, gameClock.realNow(), done.message)
            return JobOutcome.WAITING
        }

        scheduledJobRunService.finish(runId, gameClock.realNow(), done.message)
        // 끝난 것으로 적은 뒤에 알려야 거는 쪽이 이 계획을 마지막 계획으로 읽는다(PUB-02). 걸지 못해도 이 경계는 끝난 것이다(PUB-04)
        if (job.jobType == JobType.PLAN) applicationEventPublisher.publishEvent(PlanFinishedEvent(job.dueAt))
        return JobOutcome.DONE
    }

    // 계획한 줄도 보낸 것도 못 보낸 것도 없으면 카드 없이 지나간다(CNF-01-3)
    private fun detailOrNull(
        job: DueJobDto,
        hasLines: Boolean,
        plan: PlanningResultDto?,
        shipment: ShipmentResultDto?,
    ): ConfirmationDetailDto? = if (hasLines) ConfirmationDetailDto(job, plan, shipment) else null

    private enum class JobOutcome { DONE, WAITING, FAILED }

    // 일이 남길 말과 카드에 보일 것
    private class DoneJob(
        val message: String,
        val detail: ConfirmationDetailDto?,
    )

    companion object {
        private val log = LoggerFactory.getLogger(ScheduledJobFacade::class.java)
    }
}
