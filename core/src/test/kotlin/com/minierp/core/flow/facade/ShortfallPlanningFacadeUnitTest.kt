package com.minierp.core.flow.facade

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.domain.WorkingDays
import com.minierp.core.mes.scheduling.dto.internal.ShortfallDto
import com.minierp.core.mes.scheduling.exception.SchedulingErrorCode.NO_SLOT_IN_WORK_CALENDAR
import com.minierp.core.mes.scheduling.facade.SchedulingFacade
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
import org.springframework.http.HttpStatus
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

/** 모자란 생산오더 하나를 이어 붙이는 흐름을 서비스 없이 확인한다. 정말로 붙고 밀리는지는 입구의 PlanningFacadeTest 가 본다. */
class ShortfallPlanningFacadeUnitTest {

    private val schedulingFacade = mockk<SchedulingFacade>()
    private val shortfallPlanningFacade = ShortfallPlanningFacade(schedulingFacade)

    @Nested
    @DisplayName("append - 모자란 생산오더 하나를 다음 근무일의 맨 앞에 붙인다")
    inner class Append {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `계획한 작업일의 다음 근무일 06시에 붙인다`() {
                // given: 11-25 05:00 은 11-24 작업일이다. 11-25 는 쉬는 날이라 다음 근무일은 11-26 이다
                every { schedulingFacade.appendShortfall(any(), any(), any()) } just runs
                val workingDays = WorkingDays(listOf(day(24), day(26)))

                // when
                shortfallPlanningFacade.append(SHORTFALL, LocalDateTime.of(2026, 11, 25, 5, 0), workingDays)

                // then
                verify { schedulingFacade.appendShortfall(SHORTFALL, LocalDateTime.of(2026, 11, 26, 6, 0), workingDays) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `다음 근무일이 달력에 없으면 SCHEDULING_NO_SLOT_IN_WORK_CALENDAR 로 알린다`() {
                // given: 근무일이 없다

                // when & then
                assertThatThrownBy { shortfallPlanningFacade.append(SHORTFALL, LocalDateTime.of(2026, 11, 25, 5, 0), WorkingDays(emptyList())) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(NO_SLOT_IN_WORK_CALENDAR)
                assertThat(NO_SLOT_IN_WORK_CALENDAR.status).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY)
                verify(exactly = 0) { schedulingFacade.appendShortfall(any(), any(), any()) }
            }
        }
    }

    companion object {
        private val SHORTFALL = ShortfallDto(12, "SO-1", 1, 3, 1, 2, BigDecimal("45"), 8)

        private fun day(dayOfMonth: Int): LocalDate = LocalDate.of(2026, 11, dayOfMonth)
    }
}
