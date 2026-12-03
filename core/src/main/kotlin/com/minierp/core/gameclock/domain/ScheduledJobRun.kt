package com.minierp.core.gameclock.domain

import com.minierp.core.global.domain.MirrorsTable
import java.time.LocalDateTime

/** 경계마다 한 번씩 도는 일의 기록. (일, 경계)가 유일해 같은 경계를 두 번 처리하지 않는다(CLK-06). */
@MirrorsTable("scheduled_job_run")
data class ScheduledJobRun(
    val scheduledJobRunId: Long,
    val jobType: JobType,
    /** 이 일이 맡은 경계의 게임 시각 */
    val dueAt: LocalDateTime,
    val status: JobRunStatus,
    /** 실패해 다시 돈 것까지 센 횟수 */
    val attemptCount: Long,
    /** 마지막으로 시작한 실제 시각 */
    val startedAt: LocalDateTime,
    /** 끝나거나 실패한 실제 시각 */
    val finishedAt: LocalDateTime?,
    /** 실패의 이유나 처리한 건수 */
    val message: String?,
)
