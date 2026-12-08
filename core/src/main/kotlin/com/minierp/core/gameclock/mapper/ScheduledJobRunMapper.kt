package com.minierp.core.gameclock.mapper

import com.minierp.core.gameclock.domain.JobRunStatus
import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.domain.ScheduledJobRun
import com.minierp.core.gameclock.dto.internal.LastDoneDueAtDto
import org.apache.ibatis.annotations.Mapper
import java.time.LocalDateTime

@Mapper
interface ScheduledJobRunMapper {

    /** 경계 일의 번호를 시퀀스에서 먼저 받는다. 이미 줄이 있는 경계면 이 번호는 쓰이지 않는다. */
    fun findNextScheduledJobRunId(): Long

    /** 테스트에서 제약을 확인할 때 쓴다. 프로그램은 mergeStarted 로 넣는다. */
    fun insertScheduledJobRun(run: ScheduledJobRun)

    /**
     * 경계의 일을 도는 중으로 적는다. 처음이면 scheduledJobRunId 로 넣고, 실패했거나 도는 중으로 남은 줄이면 다시 도는 중으로 고치고 횟수를 올린다.
     * 끝난 줄은 고치지 않는다.
     */
    fun mergeStarted(
        scheduledJobRunId: Long,
        jobType: JobType,
        dueAt: LocalDateTime,
        startedAt: LocalDateTime,
    )

    fun findByJobTypeAndDueAt(
        jobType: JobType,
        dueAt: LocalDateTime,
    ): ScheduledJobRun?

    fun updateFinished(
        scheduledJobRunId: Long,
        status: JobRunStatus,
        finishedAt: LocalDateTime,
        message: String?,
    )

    /** 일마다 끝난 마지막 경계. 한 번도 끝나지 않은 일은 없다. */
    fun findLastDoneDueAts(): List<LastDoneDueAtDto>

    /** 사람의 확인을 기다리는 줄. 기다리는 동안 시계가 멈춰 다음 경계가 오지 않으므로 많아야 하나다. */
    fun findWaiting(): ScheduledJobRun?

    /** 확인을 기다리던 줄을 끝난 것으로 고친다. 고친 줄의 수이고, 이미 끝났으면 0 이다. */
    fun updateConfirmed(scheduledJobRunId: Long): Int
}
