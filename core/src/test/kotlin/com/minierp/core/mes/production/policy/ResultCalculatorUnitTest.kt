package com.minierp.core.mes.production.policy

import com.minierp.core.mes.production.dto.internal.ShiftCycleCountDto
import com.minierp.core.mes.production.dto.internal.ShiftResultDto
import com.minierp.core.mes.quality.dto.internal.ShiftDefectQtyDto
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
            fun `교대를 정하지 못한 불량도 마지막으로 찍은 교대에 넣는다`() {
                // given: 작업일이 끝난 뒤에 발견해 교대가 비어 있는 불량 3개
                val cycles = listOf(ShiftCycleCountDto(DAY, 880, at(17, 59)), ShiftCycleCountDto(NIGHT, 960, at(23, 59)))
                val defects = listOf(ShiftDefectQtyDto(DAY, 20), ShiftDefectQtyDto(null, 3))

                // when & then: 마지막에 찍은 것에서 나왔을 불량이다
                assertThat(ResultCalculator.calculate(cycles, defects, cavityCount = 2)).containsExactly(
                    ShiftResultDto(DAY, 880, 1760, 20, 1740),
                    ShiftResultDto(NIGHT, 960, 1920, 3, 1917),
                )
            }

            @Test
            fun `교대가 찍은 것보다 많은 불량은 앞의 교대로 넘긴다`() {
                // given: 주간에 1,000개를 찍고 야간에는 4개만 찍었다. 주간에 찍은 것의 불량 10개가 야간에 발견됐다
                val cycles = listOf(ShiftCycleCountDto(DAY, 500, at(17, 59)), ShiftCycleCountDto(NIGHT, 2, at(18, 1)))
                val defects = listOf(ShiftDefectQtyDto(NIGHT, 10))

                // when & then: 야간이 감당하지 못하는 6개는 주간에서 뺀다. 양품의 합은 1,004 - 10 = 994 다
                assertThat(ResultCalculator.calculate(cycles, defects, cavityCount = 2)).containsExactly(
                    ShiftResultDto(DAY, 500, 1000, 6, 994),
                    ShiftResultDto(NIGHT, 2, 4, 4, 0),
                )
            }

            @Test
            fun `앞의 교대에서 넘친 불량은 뒤의 교대의 양품에서 빼지 않는다`() {
                // given: 주간의 사이클이 늦게 들어와 주간에 발견한 불량이 주간에 만든 것보다 많다
                val cycles = listOf(ShiftCycleCountDto(DAY, 91, at(17, 59)), ShiftCycleCountDto(NIGHT, 198, at(23, 59)))
                val defects = listOf(ShiftDefectQtyDto(DAY, 779))

                // when & then: 양품의 합은 594 다. 만든 것의 합에서 불량의 합을 뺀 88 이 아니다
                assertThat(ResultCalculator.calculate(cycles, defects, cavityCount = 3)).containsExactly(
                    ShiftResultDto(DAY, 91, 273, 779, 0),
                    ShiftResultDto(NIGHT, 198, 594, 0, 594),
                )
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
