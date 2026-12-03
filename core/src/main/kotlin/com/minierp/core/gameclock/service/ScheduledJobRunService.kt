package com.minierp.core.gameclock.service

import com.minierp.core.gameclock.domain.JobRunStatus
import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.mapper.ScheduledJobRunMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Service
class ScheduledJobRunService(
    private val scheduledJobRunMapper: ScheduledJobRunMapper,
) {

    /** 일마다 끝낸 마지막 경계. 한 번도 끝내지 않은 일은 없다. */
    @Transactional(readOnly = true)
    fun findJobTypeToLastDoneAt(): Map<JobType, LocalDateTime> =
        scheduledJobRunMapper.findLastDoneDueAts().associate { it.jobType to it.dueAt }

    /** 경계의 일을 도는 중으로 적고 그 줄의 번호를 돌려준다. 실패했거나 도는 중으로 남은 경계면 같은 줄을 다시 쓴다(CLK-08). */
    @Transactional
    fun start(
        jobType: JobType,
        dueAt: LocalDateTime,
        startedAt: LocalDateTime,
    ): Long {
        scheduledJobRunMapper.mergeStarted(scheduledJobRunMapper.findNextScheduledJobRunId(), jobType, dueAt, startedAt)
        val run = checkNotNull(scheduledJobRunMapper.findByJobTypeAndDueAt(jobType, dueAt)) { "넣은 경계의 줄이 없다: $jobType $dueAt" }
        // 끝난 경계는 고치지 않으므로 여기에 오면 경계를 꺼내는 계산이 틀린 것이다
        check(run.status == JobRunStatus.RUNNING) { "이미 끝난 경계를 다시 돌리려 했다: $jobType $dueAt" }
        return run.scheduledJobRunId
    }

    @Transactional
    fun finish(
        scheduledJobRunId: Long,
        finishedAt: LocalDateTime,
        message: String,
    ) = scheduledJobRunMapper.updateFinished(scheduledJobRunId, JobRunStatus.DONE, finishedAt, message.take(MESSAGE_LENGTH))

    @Transactional
    fun fail(
        scheduledJobRunId: Long,
        finishedAt: LocalDateTime,
        message: String,
    ) = scheduledJobRunMapper.updateFinished(scheduledJobRunId, JobRunStatus.FAILED, finishedAt, message.take(MESSAGE_LENGTH))

    companion object {
        // message 칸의 길이(VARCHAR2(400 CHAR))
        private const val MESSAGE_LENGTH = 400
    }
}
