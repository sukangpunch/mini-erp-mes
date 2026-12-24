package com.minierp.core.gameclock.support

import com.minierp.core.gameclock.domain.JobRunStatus
import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.domain.ScheduledJobRun
import com.minierp.core.gameclock.exception.GameClockErrorCode.CONFIRMATION_WAITING
import com.minierp.core.gameclock.service.ScheduledJobRunService
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

/** 확인을 기다리는 카드가 시계를 붙잡는지 확인한다. 변경안이 끝나도 카드가 떠 있으면 시계를 켜지 않는다(APV-10). */
class ConfirmationClockHoldUnitTest {

    private val scheduledJobRunService = mockk<ScheduledJobRunService>()
    private val hold = ConfirmationClockHold(scheduledJobRunService)

    @Nested
    @DisplayName("heldBy - 확인을 기다리는 카드가 있으면 붙잡는다")
    inner class HeldBy {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `확인을 기다리는 카드가 있으면 확인을 기다린다는 오류로 붙잡는다`() {
                // given
                every { scheduledJobRunService.findWaiting() } returns
                    ScheduledJobRun(1, JobType.PLAN, AT, JobRunStatus.WAITING, 1, AT, AT, "계획 1줄, 건너뜀 0줄")

                // when & then
                assertThat(hold.heldBy()?.errorCode).isEqualTo(CONFIRMATION_WAITING)
            }

            @Test
            fun `기다리는 카드가 없으면 붙잡지 않는다`() {
                // given
                every { scheduledJobRunService.findWaiting() } returns null

                // when & then
                assertThat(hold.heldBy()).isNull()
            }
        }
    }

    companion object {
        private val AT: LocalDateTime = LocalDateTime.of(2026, 7, 3, 5, 0)
    }
}
