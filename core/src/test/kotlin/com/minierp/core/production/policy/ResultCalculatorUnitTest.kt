package com.minierp.core.production.policy

import com.minierp.core.production.dto.internal.ShiftCycleCountDto
import com.minierp.core.production.dto.internal.ShiftResultDto
import com.minierp.core.quality.dto.internal.ShiftDefectQtyDto
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

/** 실적의 계산을 DB 없이 확인한다. 주간은 1번, 야간은 2번 교대다. */
class ResultCalculatorUnitTest {

    @Nested
    @DisplayName("calculate - 교대마다 센 사이클과 불량에서 실적을 계산한다")
    inner class Calculate {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `만든 수량은 사이클 수에 칸 수를 곱한 것이고 양품은 거기서 불량을 뺀 것이다`() {
                // given: 30번 찍었고 불량이 2개다. 금형은 2칸이다
                val cycles = listOf(ShiftCycleCountDto(DAY, 30, at(7, 22)))
                val defects = listOf(ShiftDefectQtyDto(DAY, 2))

                // when & then
                assertThat(ResultCalculator.calculate(cycles, defects, cavityCount = 2))
                    .containsExactly(ShiftResultDto(DAY, cycleCount = 30, producedQty = 60, defectQty = 2, goodQty = 58))
            }

            @Test
            fun `불량이 없는 교대는 만든 것이 모두 양품이다`() {
                // given
                val cycles = listOf(ShiftCycleCountDto(DAY, 40, at(7, 20)))

                // when & then: 조립은 1칸이다
                assertThat(ResultCalculator.calculate(cycles, emptyList(), cavityCount = 1))
                    .containsExactly(ShiftResultDto(DAY, 40, 40, 0, 40))
            }

            @Test
            fun `교대마다 따로 계산한다`() {
                // given: 주간에 880번, 야간에 960번
                val cycles = listOf(ShiftCycleCountDto(DAY, 880, at(17, 59)), ShiftCycleCountDto(NIGHT, 960, at(23, 59)))
                val defects = listOf(ShiftDefectQtyDto(DAY, 20), ShiftDefectQtyDto(NIGHT, 16))

                // when & then
                assertThat(ResultCalculator.calculate(cycles, defects, cavityCount = 2)).containsExactly(
                    ShiftResultDto(DAY, 880, 1760, 20, 1740),
                    ShiftResultDto(NIGHT, 960, 1920, 16, 1904),
                )
            }

            @Test
            fun `사이클이 하나도 없으면 실적이 없다`() {
                // given: 불량 기록만 먼저 들어왔다
                val defects = listOf(ShiftDefectQtyDto(DAY, 2))

                // when & then
                assertThat(ResultCalculator.calculate(emptyList(), defects, cavityCount = 2)).isEmpty()
            }

            @Test
            fun `불량이 만든 수량보다 많으면 양품은 0 이다`() {
                // given: 한 번 찍었는데(2개) 불량 기록이 5개다
                val cycles = listOf(ShiftCycleCountDto(DAY, 1, at(7, 0)))
                val defects = listOf(ShiftDefectQtyDto(DAY, 5))

                // when & then: 불량 수량은 있는 그대로 둔다
                assertThat(ResultCalculator.calculate(cycles, defects, cavityCount = 2))
                    .containsExactly(ShiftResultDto(DAY, 1, 2, 5, 0))
            }

            @Test
            fun `찍은 것이 없는 교대에 발견한 불량은 마지막으로 찍은 교대에 넣는다`() {
                // given: 주간에만 찍었는데 야간에 불량 3개가 발견됐다
                val cycles = listOf(ShiftCycleCountDto(DAY, 52, at(7, 39)))
                val defects = listOf(ShiftDefectQtyDto(DAY, 2), ShiftDefectQtyDto(NIGHT, 3))

                // when & then: 야간의 실적은 생기지 않는다
                assertThat(ResultCalculator.calculate(cycles, defects, cavityCount = 2))
                    .containsExactly(ShiftResultDto(DAY, 52, 104, 5, 99))
            }

            @Test
            fun `마지막으로 찍은 교대는 사이클이 찍힌 시각으로 가린다`() {
                // given: 야간에 시작해 다음 날 새벽까지 찍은 뒤 불량이 주간(작업일이 끝난 뒤)에 발견됐다. 교대의 번호 순서로 고르면 틀린다
                val cycles = listOf(ShiftCycleCountDto(NIGHT, 10, at(23, 0)))
                val defects = listOf(ShiftDefectQtyDto(DAY, 1))

                // when & then
                assertThat(ResultCalculator.calculate(cycles, defects, cavityCount = 2))
                    .containsExactly(ShiftResultDto(NIGHT, 10, 20, 1, 19))
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `칸 수가 1보다 작으면 받지 않는다`() {
                // given
                val cycles = listOf(ShiftCycleCountDto(DAY, 1, at(7, 0)))

                // when & then
                assertThatThrownBy { ResultCalculator.calculate(cycles, emptyList(), cavityCount = 0) }
                    .isInstanceOf(IllegalArgumentException::class.java)
            }
        }
    }

    companion object {
        private const val DAY = 1L
        private const val NIGHT = 2L

        private fun at(
            hour: Int,
            minute: Int,
        ): LocalDateTime = LocalDateTime.of(2026, 11, 24, hour, minute)
    }
}
