package com.minierp.core.gameclock.policy

import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.dto.internal.DueJobDto
import java.time.LocalDateTime
import java.time.LocalTime

/** 지나간 경계의 일을 돌 순서로 꺼낸다(CLK-04 ~ CLK-06). */
object JobBoundaryCalculator {

    /**
     * 일마다 끝난 경계 다음부터 until 까지의 경계. 한 번도 돌지 않은 일은 시계가 시작한 시각의 경계부터다.
     * 시각 순이고, 같은 시각이면 JobType 의 순서(교대 마감이 출하보다 먼저)다.
     */
    fun dueJobs(
        jobTypeToLastDoneAt: Map<JobType, LocalDateTime>,
        startedAt: LocalDateTime,
        until: LocalDateTime,
        planAt: LocalTime,
        shiftEnds: List<LocalTime>,
    ): List<DueJobDto> = JobType.entries
        .flatMap { jobType ->
            val times = when (jobType) {
                JobType.PLAN -> listOf(planAt)
                JobType.SHIFT_CLOSE, JobType.SHIPMENT -> shiftEnds
            }
            boundaries(jobTypeToLastDoneAt[jobType], startedAt, until, times).map { DueJobDto(jobType, it) }
        }
        .sortedWith(compareBy<DueJobDto> { it.dueAt }.thenBy { it.jobType.ordinal })

    // 경계는 달력의 모든 날에 있다. 쉬는 날을 건너뛰는 것은 각 일이 한다
    private fun boundaries(
        lastDoneAt: LocalDateTime?,
        startedAt: LocalDateTime,
        until: LocalDateTime,
        times: List<LocalTime>,
    ): List<LocalDateTime> {
        val from = lastDoneAt ?: startedAt
        return generateSequence(from.toLocalDate()) { it.plusDays(1) }
            .takeWhile { it <= until.toLocalDate() }
            .flatMap { date -> times.distinct().map { date.atTime(it) } }
            // 끝난 경계는 다시 꺼내지 않는다. 시작한 시각과 같은 경계는 돈다
            .filter { if (lastDoneAt != null) it > lastDoneAt else it >= startedAt }
            .filter { it <= until }
            .toList()
    }
}
