package com.minierp.core.mes.production.policy

import com.minierp.core.master.domain.Shift
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** 작업지시와 교대가 끝났는지를 DB 없이 판정한다. 작업일은 2026-11-24 화요일이다. */
class ClosingCalculatorUnitTest {

    @Nested
    @DisplayName("isWorkOrderFinished - 작업지시가 끝났는지 판정한다")
    inner class IsWorkOrderFinished {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `지시한 수량을 다 만들면 끝난다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThat(ClosingCalculator.isWorkOrderFinished(producedQty = 104, plannedQty = 104, WORK_DATE, now = at(24, 7, 40))).isTrue()
            }

            @Test
            fun `지시한 것보다 더 만들어도 끝난다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThat(ClosingCalculator.isWorkOrderFinished(producedQty = 106, plannedQty = 104, WORK_DATE, now = at(24, 7, 45))).isTrue()
            }

            @Test
            fun `덜 만들었고 작업일이 끝나지 않았으면 끝나지 않는다`() {
                // given: 따로 준비할 것이 없다
                // when & then: 수요일 05:59:59 는 아직 화요일 작업일이다
                assertThat(ClosingCalculator.isWorkOrderFinished(producedQty = 102, plannedQty = 104, WORK_DATE, now = at(25, 5, 59, 59))).isFalse()
            }

            @Test
            fun `덜 만들었어도 다음 날 06시가 되면 끝난다`() {
                // given: 따로 준비할 것이 없다
                // when & then: 06:00 정각에 다음 작업일이 시작한다
                assertThat(ClosingCalculator.isWorkOrderFinished(producedQty = 0, plannedQty = 104, WORK_DATE, now = at(25, 6, 0))).isTrue()
            }
        }
    }

    @Nested
    @DisplayName("endedShiftIds - 그 작업일의 교대 가운데 끝난 것을 고른다")
    inner class EndedShiftIds {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `주간이 끝나기 전에는 끝난 교대가 없다`() {
                // given: 주간과 야간
                // when & then
                assertThat(ClosingCalculator.endedShiftIds(SHIFTS, WORK_DATE, now = at(24, 17, 59, 59))).isEmpty()
            }

            @Test
            fun `18시가 되면 주간이 끝난다`() {
                // given: 주간과 야간
                // when & then
                assertThat(ClosingCalculator.endedShiftIds(SHIFTS, WORK_DATE, now = at(24, 18, 0))).containsExactly(DAY)
            }

            @Test
            fun `야간은 자정을 넘겨 다음 날 06시에 끝난다`() {
                // given: 주간과 야간
                // when & then: 수요일 새벽에는 아직 야간이다
                assertThat(ClosingCalculator.endedShiftIds(SHIFTS, WORK_DATE, now = at(25, 3, 0))).containsExactly(DAY)
                assertThat(ClosingCalculator.endedShiftIds(SHIFTS, WORK_DATE, now = at(25, 6, 0))).containsExactlyInAnyOrder(DAY, NIGHT)
            }

            @Test
            fun `작업일이 시작하기 전에 시작하는 교대는 다음 날의 것이다`() {
                // given: 3교대(06~14, 14~22, 22~06)에 새벽 교대(02~06)를 더한 것처럼 시작이 06시보다 이른 교대
                val dawn = Shift(DAWN, "새벽", "02:00", "06:00")

                // when & then: 화요일 작업일의 새벽 교대는 수요일 02 ~ 06시다
                assertThat(ClosingCalculator.endedShiftIds(listOf(dawn), WORK_DATE, now = at(24, 18, 0))).isEmpty()
                assertThat(ClosingCalculator.endedShiftIds(listOf(dawn), WORK_DATE, now = at(25, 6, 0))).containsExactly(DAWN)
            }
        }
    }

    companion object {
        private const val DAY = 1L
        private const val NIGHT = 2L
        private const val DAWN = 3L
        private val WORK_DATE: LocalDate = LocalDate.of(2026, 11, 24)
        private val SHIFTS = listOf(Shift(DAY, "주간", "06:00", "18:00"), Shift(NIGHT, "야간", "18:00", "06:00"))

        private fun at(
            dayOfMonth: Int,
            hour: Int,
            minute: Int,
            second: Int = 0,
        ): LocalDateTime = LocalDateTime.of(2026, 11, dayOfMonth, hour, minute, second)
    }
}
