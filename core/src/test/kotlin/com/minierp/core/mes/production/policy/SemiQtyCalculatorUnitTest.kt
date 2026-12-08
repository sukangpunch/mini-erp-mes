package com.minierp.core.mes.production.policy

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.math.BigDecimal

/** 조립이 쓴 성형품의 수를 값의 경우마다 확인한다(ASM-01). */
class SemiQtyCalculatorUnitTest {

    @Nested
    @DisplayName("calculate - 조립이 만든 수량에 든 성형품의 수를 계산한다")
    inner class Calculate {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @ParameterizedTest(name = "만든 {0}개, 완제품 하나에 {1}개 → {2}")
            @CsvSource(
                // 시나리오의 공장: 완제품 하나에 성형품 하나
                "100, 1, 100",
                // 불량 난 것까지 만든 수량이다
                "99, 1, 99",
                // 완제품 하나에 성형품 둘
                "50, 2, 100",
                // 1.5 → 2. 반쪽은 쓸 수 없다
                "3, 0.5, 2",
                // 나누어떨어진다
                "4, 0.5, 2",
                // 만든 것이 없다
                "0, 1, 0",
            )
            fun `만든 수량 × BOM 수량을 올린다`(
                producedQty: Long,
                qtyPer: BigDecimal,
                expected: Long,
            ) {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThat(SemiQtyCalculator.calculate(producedQty, qtyPer)).isEqualTo(expected)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `만든 수량이 0 보다 작으면 받지 않는다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThatThrownBy { SemiQtyCalculator.calculate(-1, BigDecimal.ONE) }.isInstanceOf(IllegalArgumentException::class.java)
            }

            @Test
            fun `BOM 수량이 0 이하면 받지 않는다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThatThrownBy { SemiQtyCalculator.calculate(10, BigDecimal.ZERO) }.isInstanceOf(IllegalArgumentException::class.java)
            }
        }
    }
}
