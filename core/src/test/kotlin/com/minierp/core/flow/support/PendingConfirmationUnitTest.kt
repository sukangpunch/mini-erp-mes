package com.minierp.core.flow.support

import com.minierp.core.flow.dto.internal.ConfirmationDetailDto
import com.minierp.core.flow.dto.internal.PlanningResultDto
import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.dto.internal.DueJobDto
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

/** 확인을 기다리는 일이 한 것을 쥐고 있다가 그 일의 것만 내주는지 확인한다(CNF-01). */
class PendingConfirmationUnitTest {

    private val pendingConfirmation = PendingConfirmation()

    @Nested
    @DisplayName("find - 그 경계의 일이 한 것을 꺼낸다")
    inner class Find {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `쥐고 있는 것이 그 경계의 일이면 돌려준다`() {
                // given
                val detail = ConfirmationDetailDto(PLAN, PlanningResultDto(emptyList(), emptyList(), 0, emptyList()), null)
                pendingConfirmation.hold(detail)

                // when & then
                assertThat(pendingConfirmation.find(PLAN)).isEqualTo(detail)
            }

            @Test
            fun `다른 경계의 것이거나 비웠으면 null 이다`() {
                // given: core 를 다시 켜면 쥐고 있던 것이 없다
                pendingConfirmation.hold(ConfirmationDetailDto(PLAN, PlanningResultDto(emptyList(), emptyList(), 0, emptyList()), null))

                // when & then
                assertThat(pendingConfirmation.find(DueJobDto(JobType.SHIPMENT, PLAN.dueAt.plusHours(1)))).isNull()
                pendingConfirmation.clear()
                assertThat(pendingConfirmation.find(PLAN)).isNull()
            }
        }
    }

    companion object {
        private val PLAN = DueJobDto(JobType.PLAN, LocalDateTime.of(2026, 12, 10, 5, 0))
    }
}
