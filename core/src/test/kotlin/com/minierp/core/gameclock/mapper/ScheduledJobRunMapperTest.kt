package com.minierp.core.gameclock.mapper

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.gameclock.domain.JobRunStatus
import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.domain.ScheduledJobRun
import com.minierp.core.gameclock.dto.internal.LastDoneDueAtDto
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.dao.DuplicateKeyException
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/** 경계 일의 기록 매퍼의 SQL 을 실제 Oracle 에서 확인한다. 넣은 줄은 테스트가 끝날 때 되돌아간다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class ScheduledJobRunMapperTest {

    @Autowired
    lateinit var scheduledJobRunMapper: ScheduledJobRunMapper

    @Nested
    @DisplayName("findNextScheduledJobRunId - 경계 일의 번호를 시퀀스에서 받는다")
    inner class FindNextScheduledJobRunId {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `한 트랜잭션에서 부를 때마다 더 큰 번호를 받는다`() {
                // given: 사이에 다른 문장 없이 두 번 부른다. MyBatis 의 캐시가 앞의 번호를 돌려주면 안 된다

                // when
                val first = scheduledJobRunMapper.findNextScheduledJobRunId()
                val second = scheduledJobRunMapper.findNextScheduledJobRunId()

                // then
                assertThat(second).isGreaterThan(first)
            }
        }
    }

    @Nested
    @DisplayName("mergeStarted - 경계의 일을 도는 중으로 적는다")
    inner class MergeStarted {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `처음 도는 경계면 한 번째로 도는 줄을 넣는다`() {
                // given
                val id = scheduledJobRunMapper.findNextScheduledJobRunId()

                // when
                scheduledJobRunMapper.mergeStarted(id, JobType.PLAN, DUE_AT, startedAt = real(10, 0))

                // then
                assertThat(scheduledJobRunMapper.findByJobTypeAndDueAt(JobType.PLAN, DUE_AT))
                    .isEqualTo(ScheduledJobRun(id, JobType.PLAN, DUE_AT, JobRunStatus.RUNNING, 1, real(10, 0), null, null))
            }

            @Test
            fun `실패했던 경계면 같은 줄을 다시 도는 중으로 고치고 횟수를 하나 올린다`() {
                // given: 한 번 돌다 실패했다
                val id = started(JobType.PLAN)
                scheduledJobRunMapper.updateFinished(id, JobRunStatus.FAILED, real(10, 1), "이미 실행 중")

                // when: 받아 둔 새 번호는 쓰이지 않는다
                scheduledJobRunMapper.mergeStarted(scheduledJobRunMapper.findNextScheduledJobRunId(), JobType.PLAN, DUE_AT, startedAt = real(10, 2))

                // then
                assertThat(scheduledJobRunMapper.findByJobTypeAndDueAt(JobType.PLAN, DUE_AT))
                    .isEqualTo(ScheduledJobRun(id, JobType.PLAN, DUE_AT, JobRunStatus.RUNNING, 2, real(10, 2), null, null))
            }

            @Test
            fun `도는 중으로 남은 경계면 다시 도는 중으로 고치고 횟수를 하나 올린다`() {
                // given: 돌다가 core 가 죽어 도는 중으로 남았다
                val id = started(JobType.SHIFT_CLOSE)

                // when
                scheduledJobRunMapper.mergeStarted(scheduledJobRunMapper.findNextScheduledJobRunId(), JobType.SHIFT_CLOSE, DUE_AT, startedAt = real(11, 0))

                // then
                assertThat(scheduledJobRunMapper.findByJobTypeAndDueAt(JobType.SHIFT_CLOSE, DUE_AT))
                    .extracting("scheduledJobRunId", "attemptCount", "startedAt").containsExactly(id, 2L, real(11, 0))
            }

            @Test
            fun `끝난 경계면 고치지 않는다`() {
                // given
                val id = started(JobType.SHIPMENT)
                scheduledJobRunMapper.updateFinished(id, JobRunStatus.DONE, real(10, 1), "보냄 1")

                // when
                scheduledJobRunMapper.mergeStarted(scheduledJobRunMapper.findNextScheduledJobRunId(), JobType.SHIPMENT, DUE_AT, startedAt = real(11, 0))

                // then
                assertThat(scheduledJobRunMapper.findByJobTypeAndDueAt(JobType.SHIPMENT, DUE_AT))
                    .isEqualTo(ScheduledJobRun(id, JobType.SHIPMENT, DUE_AT, JobRunStatus.DONE, 1, real(10, 0), real(10, 1), "보냄 1"))
            }
        }
    }

    @Nested
    @DisplayName("insertScheduledJobRun - 경계 일의 줄을 그대로 넣는다")
    inner class InsertScheduledJobRun {

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `같은 일의 같은 경계는 두 번 넣지 못한다`() {
                // given
                started(JobType.PLAN)
                val again = run(JobType.PLAN, JobRunStatus.RUNNING, finishedAt = null)

                // when & then: uk_scheduled_job_run_job_type_due_at
                assertThatThrownBy { scheduledJobRunMapper.insertScheduledJobRun(again) }
                    .isInstanceOf(DuplicateKeyException::class.java)
                    .hasMessageContaining("UK_SCHEDULED_JOB_RUN_JOB_TYPE_DUE_AT")
            }

            @Test
            fun `도는 중인데 끝난 시각이 있으면 넣지 못한다`() {
                // given
                val wrong = run(JobType.PLAN, JobRunStatus.RUNNING, finishedAt = real(10, 1))

                // when & then: ck_scheduled_job_run_finished_at
                assertThatThrownBy { scheduledJobRunMapper.insertScheduledJobRun(wrong) }
                    .isInstanceOf(DataIntegrityViolationException::class.java)
                    .hasMessageContaining("CK_SCHEDULED_JOB_RUN_FINISHED_AT")
            }

            @Test
            fun `확인을 기다리는데 끝난 시각이 없으면 넣지 못한다`() {
                // given: 기다리는 줄은 일을 마친 뒤라 끝난 시각이 있다
                val wrong = run(JobType.PLAN, JobRunStatus.WAITING, finishedAt = null)

                // when & then: ck_scheduled_job_run_finished_at
                assertThatThrownBy { scheduledJobRunMapper.insertScheduledJobRun(wrong) }
                    .isInstanceOf(DataIntegrityViolationException::class.java)
                    .hasMessageContaining("CK_SCHEDULED_JOB_RUN_FINISHED_AT")
            }

            @Test
            fun `끝났는데 끝난 시각이 없으면 넣지 못한다`() {
                // given
                val wrong = run(JobType.PLAN, JobRunStatus.DONE, finishedAt = null)

                // when & then: ck_scheduled_job_run_finished_at
                assertThatThrownBy { scheduledJobRunMapper.insertScheduledJobRun(wrong) }
                    .isInstanceOf(DataIntegrityViolationException::class.java)
                    .hasMessageContaining("CK_SCHEDULED_JOB_RUN_FINISHED_AT")
            }
        }
    }

    @Nested
    @DisplayName("updateFinished - 경계의 일을 끝났거나 실패한 것으로 고친다")
    inner class UpdateFinished {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `끝난 시각과 남길 말을 적는다`() {
                // given
                val id = started(JobType.PLAN)

                // when
                scheduledJobRunMapper.updateFinished(id, JobRunStatus.DONE, real(10, 5), "계획 2줄")

                // then
                assertThat(scheduledJobRunMapper.findByJobTypeAndDueAt(JobType.PLAN, DUE_AT))
                    .extracting("status", "finishedAt", "message").containsExactly(JobRunStatus.DONE, real(10, 5), "계획 2줄")
            }
        }
    }

    @Nested
    @DisplayName("findWaiting - 사람의 확인을 기다리는 경계의 일을 읽는다")
    inner class FindWaiting {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `확인을 기다리는 줄을 읽는다`() {
                // given: CNF-01. 계획을 해 두고 확인을 기다린다
                finished(JobType.SHIPMENT, DUE_AT.minusDays(1), JobRunStatus.DONE)
                finished(JobType.PLAN, DUE_AT, JobRunStatus.WAITING)

                // when & then
                assertThat(scheduledJobRunMapper.findWaiting())
                    .extracting("jobType", "dueAt", "status", "finishedAt").containsExactly(JobType.PLAN, DUE_AT, JobRunStatus.WAITING, real(10, 1))
            }

            @Test
            fun `기다리는 줄이 없으면 null 이다`() {
                // given
                finished(JobType.PLAN, DUE_AT, JobRunStatus.DONE)

                // when & then
                assertThat(scheduledJobRunMapper.findWaiting()).isNull()
            }
        }
    }

    @Nested
    @DisplayName("updateConfirmed - 확인을 기다리던 줄을 끝난 것으로 고친다")
    inner class UpdateConfirmed {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `기다리던 줄이면 끝난 것으로 고치고 1 을 돌려준다`() {
                // given
                finished(JobType.PLAN, DUE_AT, JobRunStatus.WAITING)
                val id = checkNotNull(scheduledJobRunMapper.findWaiting()).scheduledJobRunId

                // when
                val updated = scheduledJobRunMapper.updateConfirmed(id)

                // then: 끝난 마지막 경계로 읽혀야 작업지시 목록이 이 계획의 시각으로 걸린다
                assertThat(updated).isEqualTo(1)
                assertThat(scheduledJobRunMapper.findLastDoneDueAts()).containsExactly(LastDoneDueAtDto(JobType.PLAN, DUE_AT))
            }

            @Test
            fun `이미 끝난 줄이면 고치지 않고 0 을 돌려준다`() {
                // given: 두 곳에서 동시에 확인을 눌렀다
                finished(JobType.PLAN, DUE_AT, JobRunStatus.DONE)
                val id = checkNotNull(scheduledJobRunMapper.findByJobTypeAndDueAt(JobType.PLAN, DUE_AT)).scheduledJobRunId

                // when & then
                assertThat(scheduledJobRunMapper.updateConfirmed(id)).isEqualTo(0)
            }
        }
    }

    @Nested
    @DisplayName("findLastDoneDueAts - 일마다 끝난 마지막 경계를 읽는다")
    inner class FindLastDoneDueAts {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `끝난 줄 가운데 가장 늦은 경계만 일마다 하나씩 읽고 실패하거나 도는 중인 줄은 보지 않는다`() {
                // given: 계획은 07-02 와 07-03 이 끝났고 07-04 는 실패했다. 출하는 도는 중이다
                finished(JobType.PLAN, DUE_AT.minusDays(1), JobRunStatus.DONE)
                finished(JobType.PLAN, DUE_AT, JobRunStatus.DONE)
                finished(JobType.PLAN, DUE_AT.plusDays(1), JobRunStatus.FAILED)
                scheduledJobRunMapper.mergeStarted(scheduledJobRunMapper.findNextScheduledJobRunId(), JobType.SHIPMENT, DUE_AT, real(10, 0))

                // when & then
                assertThat(scheduledJobRunMapper.findLastDoneDueAts()).containsExactly(LastDoneDueAtDto(JobType.PLAN, DUE_AT))
            }

            @Test
            fun `끝난 줄이 없으면 빈 목록이다`() {
                // given: 아직 아무 일도 돌지 않았다. 다른 테스트는 넣은 줄을 지운다

                // when & then
                assertThat(scheduledJobRunMapper.findLastDoneDueAts()).isEmpty()
            }
        }
    }

    // DUE_AT 의 경계를 도는 중으로 적고 번호를 돌려준다
    private fun started(jobType: JobType): Long {
        val id = scheduledJobRunMapper.findNextScheduledJobRunId()
        scheduledJobRunMapper.mergeStarted(id, jobType, DUE_AT, real(10, 0))
        return id
    }

    private fun finished(
        jobType: JobType,
        dueAt: LocalDateTime,
        status: JobRunStatus,
    ) {
        val id = scheduledJobRunMapper.findNextScheduledJobRunId()
        scheduledJobRunMapper.mergeStarted(id, jobType, dueAt, real(10, 0))
        scheduledJobRunMapper.updateFinished(id, status, real(10, 1), null)
    }

    private fun run(
        jobType: JobType,
        status: JobRunStatus,
        finishedAt: LocalDateTime?,
    ) = ScheduledJobRun(scheduledJobRunMapper.findNextScheduledJobRunId(), jobType, DUE_AT, status, 1, real(10, 0), finishedAt, null)

    companion object {
        private val DUE_AT: LocalDateTime = LocalDateTime.of(2026, 7, 3, 5, 0)

        private fun real(
            hour: Int,
            minute: Int,
        ): LocalDateTime = LocalDateTime.of(2026, 12, 3, hour, minute)
    }
}
