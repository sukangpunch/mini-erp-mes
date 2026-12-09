package com.minierp.core.mes.scheduling.policy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDateTime

/**
 * 모자란 수량의 계산. 시나리오(production-result.md 의 "모자란 것을 이어 붙이는 방법")와 조각 4 질문의 숫자를 쓴다.
 * 사출기 M-03 은 금형 X(2칸, 사이클 40초)로 1시간에 최대 180개를 찍는다.
 */
class ShortfallCalculatorUnitTest {

    @Nested
    @DisplayName("expectedQty - 작업일이 끝날 때까지 더 찍을 수 있는 최대 수량을 셈한다")
    inner class ExpectedQty {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `남은 지시 수량이 1시간 최대보다 많으면 1시간 최대만큼이다`() {
                // given: 1,040개 가운데 740개를 찍어 300개가 남았다

                // when
                val qty = ShortfallCalculator.expectedQty(remainingQty = 300, from = at(5, 0), until = at(6, 0), cavityCount = 2, cycleTimeSec = FORTY)

                // then: 3,600초 ÷ 40초 = 90사이클 × 2칸
                assertThat(qty).isEqualTo(180)
            }

            @Test
            fun `남은 지시 수량이 1시간 최대보다 적으면 남은 수량만큼이다`() {
                // given: 설비는 지시 수량보다 더 찍지 않는다

                // when
                val qty = ShortfallCalculator.expectedQty(remainingQty = 24, from = at(5, 0), until = at(6, 0), cavityCount = 2, cycleTimeSec = FORTY)

                // then
                assertThat(qty).isEqualTo(24)
            }

            @Test
            fun `사이클 한 번을 다 채우지 못하는 시간은 세지 않는다`() {
                // given: 05:59:30 부터 30초가 남았다

                // when
                val qty = ShortfallCalculator.expectedQty(remainingQty = 300, from = at(5, 59, 30), until = at(6, 0), cavityCount = 2, cycleTimeSec = FORTY)

                // then
                assertThat(qty).isZero()
            }

            @Test
            fun `작업일이 이미 끝났거나 남은 지시 수량이 없으면 0 이다`() {
                // given: 따로 준비할 것이 없다

                // when
                val afterEnd = ShortfallCalculator.expectedQty(remainingQty = 300, from = at(6, 10), until = at(6, 0), cavityCount = 2, cycleTimeSec = FORTY)
                val nothingLeft = ShortfallCalculator.expectedQty(remainingQty = 0, from = at(5, 0), until = at(6, 0), cavityCount = 2, cycleTimeSec = FORTY)
                val overProduced = ShortfallCalculator.expectedQty(remainingQty = -4, from = at(5, 0), until = at(6, 0), cavityCount = 2, cycleTimeSec = FORTY)

                // then
                assertThat(afterEnd).isZero()
                assertThat(nothingLeft).isZero()
                assertThat(overProduced).isZero()
            }
        }
    }

    @Nested
    @DisplayName("appendQty - 이어 붙일 지시 수량을 셈한다")
    inner class AppendQty {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `모자란 양품을 예상 수율로 나누고 칸 수의 배수로 올린다`() {
                // given: 필요 1,000개, 양품 700개, 남은 1시간 예상 180개. 120개가 모자란다

                // when
                val qty = ShortfallCalculator.appendQty(requiredQty = 1000, goodQty = 700, expectedQty = 180, expectedYield = BigDecimal("0.96"), cavityCount = 2)

                // then: 120 ÷ 0.96 = 125 → 126
                assertThat(qty).isEqualTo(126)
            }

            @Test
            fun `모자라지 않으면 0 이다`() {
                // given: 따로 준비할 것이 없다

                // when
                val exact = ShortfallCalculator.appendQty(requiredQty = 1000, goodQty = 820, expectedQty = 180, expectedYield = BigDecimal("0.96"), cavityCount = 2)
                val over = ShortfallCalculator.appendQty(requiredQty = 1000, goodQty = 1010, expectedQty = 0, expectedYield = BigDecimal("0.96"), cavityCount = 2)

                // then
                assertThat(exact).isZero()
                assertThat(over).isZero()
            }
        }
    }

    companion object {
        private val FORTY = BigDecimal("40.00")

        private fun at(
            hour: Int,
            minute: Int,
            second: Int = 0,
        ): LocalDateTime = LocalDateTime.of(2026, 12, 10, hour, minute, second)
    }
}
