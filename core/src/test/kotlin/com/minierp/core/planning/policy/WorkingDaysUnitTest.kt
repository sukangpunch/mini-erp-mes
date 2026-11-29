package com.minierp.core.planning.policy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** 근무일을 찾는 계산을 확인한다. 시나리오 PLAN-06 을 옮겼다. 11-23 은 월요일이다. */
class WorkingDaysUnitTest {

    // 11-23(월) ~ 11-27(금)과 11-30(월). 11-25(수)는 쉬는 날이다
    private val workingDays = WorkingDays(listOf(23, 24, 26, 27, 30).map { day(it) })

    @Nested
    @DisplayName("nextAfter - 그날 다음의 근무일을 찾는다")
    inner class NextAfter {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `월요일의 다음 근무일은 화요일이다`() {
                // given: 근무일은 위에 있다

                // when & then: 그날 자신은 근무일이어도 답이 아니다
                assertThat(workingDays.nextAfter(day(23))).isEqualTo(day(24))
            }

            @Test
            fun `금요일의 다음 근무일은 월요일이다`() {
                // given: 근무일은 위에 있다

                // when & then
                assertThat(workingDays.nextAfter(day(27))).isEqualTo(day(30))
            }

            @Test
            fun `쉬는 날은 건너뛴다`() {
                // given: 수요일(11-25)이 쉬는 날이다

                // when & then
                assertThat(workingDays.nextAfter(day(24))).isEqualTo(day(26))
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `달력에 더 적힌 근무일이 없으면 찾지 못한다`() {
                // given: 마지막 근무일은 11-30 이다

                // when & then
                assertThat(workingDays.nextAfter(day(30))).isNull()
            }
        }
    }

    @Nested
    @DisplayName("firstOnOrAfter - 그날이거나 그 뒤의 첫 근무일을 찾는다")
    inner class FirstOnOrAfter {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `근무일이면 그날이다`() {
                // given: 근무일은 위에 있다

                // when & then
                assertThat(workingDays.firstOnOrAfter(day(24))).isEqualTo(day(24))
            }

            @Test
            fun `쉬는 날이면 그 뒤의 첫 근무일이다`() {
                // given: 토요일(11-28)

                // when & then
                assertThat(workingDays.firstOnOrAfter(day(28))).isEqualTo(day(30))
            }
        }
    }

    private fun day(dayOfMonth: Int): LocalDate = LocalDate.of(2026, 11, dayOfMonth)
}
