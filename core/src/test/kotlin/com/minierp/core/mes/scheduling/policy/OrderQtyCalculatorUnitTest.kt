package com.minierp.core.mes.scheduling.policy

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.math.BigDecimal

/** 지시 수량의 계산을 값의 경우마다 확인한다. 시나리오 PLAN-05 의 숫자를 그대로 옮겼다. */
class OrderQtyCalculatorUnitTest {

    @Nested
    @DisplayName("calculate - 지시 수량을 계산한다")
    inner class Calculate {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @ParameterizedTest(name = "필요 {0}, 수율 {1}, {2}칸 → {3}")
            @CsvSource(
                // 2,040.8 → 2,041 → 2칸의 배수
                "2000, 0.98, 2, 2042",
                // 나누어떨어진다. 소수 계산의 오차로 1,001 이 되면 안 된다
                "980, 0.98, 2, 1000",
                // 올릴 것이 없다
                "100, 1, 1, 100",
                // 한 사이클에 4개가 나온다
                "1, 1, 4, 4",
                // 3.06 → 4 → 4
                "3, 0.98, 2, 4",
                // 2,105.26 → 2,106 → 2,106
                "2000, 0.95, 2, 2106",
                // 조립: 101.01 → 102
                "100, 0.99, 1, 102",
                // 조립이 버릴 것까지 준비하는 성형품: 104.08 → 105 → 106
                "102, 0.98, 2, 106",
                // 사흘짜리 작업: 10,204.08 → 10,205 → 10,206
                "10000, 0.98, 2, 10206",
            )
            fun `필요 수량을 수율로 나눠 올리고 칸 수의 배수로 다시 올린다`(
                requiredQty: Long,
                expectedYield: BigDecimal,
                cavityCount: Long,
                expected: Long,
            ) {
                // given: 값은 표에 있다

                // when
                val plannedQty = OrderQtyCalculator.calculate(requiredQty, expectedYield, cavityCount)

                // then
                assertThat(plannedQty).isEqualTo(expected)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @ParameterizedTest(name = "필요 {0}, 수율 {1}, {2}칸")
            @CsvSource(
                // 필요 수량이 없으면 생산오더를 만들지 않는다. 계산을 부를 일이 아니다
                "0, 0.98, 2",
                "-1, 0.98, 2",
                // 0 으로 나눌 수 없고, 100% 를 넘는 수율은 없다
                "100, 0, 2",
                "100, 1.01, 2",
                "100, 0.98, 0",
            )
            fun `받을 수 없는 값이면 계산하지 않는다`(
                requiredQty: Long,
                expectedYield: BigDecimal,
                cavityCount: Long,
            ) {
                // given: 값은 표에 있다

                // when & then
                assertThatThrownBy { OrderQtyCalculator.calculate(requiredQty, expectedYield, cavityCount) }
                    .isInstanceOf(IllegalArgumentException::class.java)
            }
        }
    }
}
