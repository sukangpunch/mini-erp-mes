package com.minierp.core.gameclock.scheduler

import com.minierp.core.gameclock.dto.internal.WakeResultDto
import com.minierp.core.gameclock.facade.ScheduledJobFacade
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifyOrder
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

/** 스케줄러가 앞의 깨움이 돌려준 매분 실적의 분을 다음 깨움에 넘기는지 확인한다. */
class GameClockSchedulerUnitTest {

    private val scheduledJobFacade = mockk<ScheduledJobFacade>()
    private val gameClockScheduler = GameClockScheduler(scheduledJobFacade)

    @Nested
    @DisplayName("wake - 경비원을 깨운다")
    inner class Wake {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `처음에는 빈 값을 넘기고 그 뒤로는 앞의 깨움이 돌려준 분을 넘긴다`() {
                // given
                every { scheduledJobFacade.wake(null) } returns WakeResultDto(emptyList(), null, MINUTE)
                every { scheduledJobFacade.wake(MINUTE) } returns WakeResultDto(emptyList(), null, MINUTE)

                // when
                gameClockScheduler.wake()
                gameClockScheduler.wake()

                // then
                verifyOrder {
                    scheduledJobFacade.wake(null)
                    scheduledJobFacade.wake(MINUTE)
                }
            }
        }
    }

    companion object {
        private val MINUTE: LocalDateTime = LocalDateTime.of(2026, 7, 3, 6, 10)
    }
}
