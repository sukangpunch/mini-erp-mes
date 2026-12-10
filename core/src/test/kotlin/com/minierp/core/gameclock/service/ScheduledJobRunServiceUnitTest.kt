package com.minierp.core.gameclock.service

import com.minierp.core.gameclock.domain.JobRunStatus
import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.domain.ScheduledJobRun
import com.minierp.core.gameclock.dto.internal.LastDoneDueAtDto
import com.minierp.core.gameclock.exception.GameClockErrorCode.BOUNDARY_RUNNING
import com.minierp.core.gameclock.exception.GameClockErrorCode.CONFIRMATION_WAITING
import com.minierp.core.gameclock.mapper.ScheduledJobRunMapper
import com.minierp.core.gameclock.support.GameClock
import com.minierp.core.global.exception.BusinessException
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

/** 경계 일의 기록 서비스의 로직을 매퍼 없이 확인한다. SQL 이 맞는지는 ScheduledJobRunMapperTest 가 본다. */
class ScheduledJobRunServiceUnitTest {

    private val scheduledJobRunMapper = mockk<ScheduledJobRunMapper>()
    private val gameClock = mockk<GameClock> {
        every { isAtBoundary() } returns false
    }
    private val scheduledJobRunService = ScheduledJobRunService(scheduledJobRunMapper, gameClock)

    @Nested
    @DisplayName("start - 경계의 일을 도는 중으로 적고 그 줄의 번호를 돌려준다")
    inner class Start {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `다시 도는 경계면 받아 둔 번호가 아니라 원래 줄의 번호를 돌려준다`() {
                // given: 실패했던 줄(3번)이 다시 도는 중으로 고쳐진다
                every { scheduledJobRunMapper.findNextScheduledJobRunId() } returns 9
                every { scheduledJobRunMapper.mergeStarted(9, JobType.PLAN, DUE_AT, REAL) } just runs
                every { scheduledJobRunMapper.findByJobTypeAndDueAt(JobType.PLAN, DUE_AT) } returns run(3, JobRunStatus.RUNNING)

                // when & then
                assertThat(scheduledJobRunService.start(JobType.PLAN, DUE_AT, REAL)).isEqualTo(3)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `이미 끝난 경계면 다시 돌리지 않고 멈춘다`() {
                // given: 경계 계산이 틀려 끝난 경계를 다시 꺼냈다
                every { scheduledJobRunMapper.findNextScheduledJobRunId() } returns 9
                every { scheduledJobRunMapper.mergeStarted(any(), any(), any(), any()) } just runs
                every { scheduledJobRunMapper.findByJobTypeAndDueAt(JobType.PLAN, DUE_AT) } returns run(3, JobRunStatus.DONE)

                // when & then: 업무 오류가 아니라 프로그램의 잘못이다
                assertThatThrownBy { scheduledJobRunService.start(JobType.PLAN, DUE_AT, REAL) }
                    .isInstanceOf(IllegalStateException::class.java)
            }
        }
    }

    @Nested
    @DisplayName("fail - 경계의 일을 실패한 것으로 적는다")
    inner class Fail {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `남길 말이 칸보다 길면 칸에 맞게 자른다`() {
                // given
                every { scheduledJobRunMapper.updateFinished(any(), any(), any(), any()) } just runs

                // when
                scheduledJobRunService.fail(3, REAL, "가".repeat(500))

                // then
                verify(exactly = 1) { scheduledJobRunMapper.updateFinished(3, JobRunStatus.FAILED, REAL, "가".repeat(400)) }
            }
        }
    }

    @Nested
    @DisplayName("finish - 경계의 일을 끝난 것으로 적는다")
    inner class Finish {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `끝난 것으로 고친다`() {
                // given
                every { scheduledJobRunMapper.updateFinished(any(), any(), any(), any()) } just runs

                // when
                scheduledJobRunService.finish(3, REAL, "계획 2줄")

                // then
                verify(exactly = 1) { scheduledJobRunMapper.updateFinished(3, JobRunStatus.DONE, REAL, "계획 2줄") }
            }
        }
    }

    @Nested
    @DisplayName("waitForConfirmation - 경계의 일을 해 두고 확인을 기다리는 것으로 적는다")
    inner class WaitForConfirmation {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `확인을 기다리는 것으로 고친다`() {
                // given
                every { scheduledJobRunMapper.updateFinished(any(), any(), any(), any()) } just runs

                // when
                scheduledJobRunService.waitForConfirmation(3, REAL, "계획 3줄, 건너뜀 0줄")

                // then
                verify(exactly = 1) { scheduledJobRunMapper.updateFinished(3, JobRunStatus.WAITING, REAL, "계획 3줄, 건너뜀 0줄") }
            }
        }
    }

    @Nested
    @DisplayName("checkNotWaiting - 확인을 기다리는 일이 있으면 거절한다")
    inner class CheckNotWaiting {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `기다리는 일이 없으면 지나간다`() {
                // given
                every { scheduledJobRunMapper.findWaiting() } returns null

                // when & then
                scheduledJobRunService.checkNotWaiting()
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `기다리는 일이 있으면 409 로 거절한다 (CNF-03)`() {
                // given
                every { scheduledJobRunMapper.findWaiting() } returns
                    ScheduledJobRun(3, JobType.PLAN, DUE_AT, JobRunStatus.WAITING, 1, REAL, REAL, null)

                // when & then
                assertThatThrownBy { scheduledJobRunService.checkNotWaiting() }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode").isEqualTo(CONFIRMATION_WAITING)
            }

            @Test
            fun `경계의 일이 도는 중이면 카드가 뜨기 전이라도 409 로 거절한다 (CNF-03-3)`() {
                // given: 경비원이 시계를 멈추고 기록을 기다리거나 계획을 돌리고 있다
                every { scheduledJobRunMapper.findWaiting() } returns null
                every { gameClock.isAtBoundary() } returns true

                // when & then
                assertThatThrownBy { scheduledJobRunService.checkNotWaiting() }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode").isEqualTo(BOUNDARY_RUNNING)
            }
        }
    }

    @Nested
    @DisplayName("confirm - 확인을 기다리던 경계의 일을 끝난 것으로 고친다")
    inner class Confirm {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `고쳤으면 true, 이미 끝나 고친 줄이 없으면 false 를 돌려준다`() {
                // given
                every { scheduledJobRunMapper.updateConfirmed(3) } returns 1
                every { scheduledJobRunMapper.updateConfirmed(4) } returns 0

                // when & then
                assertThat(scheduledJobRunService.confirm(3)).isTrue()
                assertThat(scheduledJobRunService.confirm(4)).isFalse()
            }
        }
    }

    @Nested
    @DisplayName("findJobTypeToLastDoneAt - 일마다 끝난 마지막 경계를 읽는다")
    inner class FindJobTypeToLastDoneAt {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `일을 열쇠로 묶어 돌려준다`() {
                // given
                every { scheduledJobRunMapper.findLastDoneDueAts() } returns listOf(LastDoneDueAtDto(JobType.PLAN, DUE_AT))

                // when & then
                assertThat(scheduledJobRunService.findJobTypeToLastDoneAt()).isEqualTo(mapOf(JobType.PLAN to DUE_AT))
            }
        }
    }

    private fun run(
        id: Long,
        status: JobRunStatus,
    ) = ScheduledJobRun(id, JobType.PLAN, DUE_AT, status, 1, REAL, null, null)

    companion object {
        private val DUE_AT: LocalDateTime = LocalDateTime.of(2026, 7, 3, 5, 0)
        private val REAL: LocalDateTime = LocalDateTime.of(2026, 12, 3, 10, 0)
    }
}
