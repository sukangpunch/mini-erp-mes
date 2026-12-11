package com.minierp.core.mes.quality.policy

import com.minierp.core.mes.quality.dto.internal.DefectSummaryRowDto
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal

/** 불량 요약의 묶음 하나에서 불량률, 예상 불량률, 차이를 내는 계산(DEF-02, DEF-03). */
class DefectRateCalculatorUnitTest {

    @Nested
    @DisplayName("calculate - 묶음의 수량으로 비율을 낸다")
    inner class Calculate {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `불량률과 예상 불량률을 만든 수량으로 나누고 차이는 둘의 차다`() {
                // given: 시나리오의 합계. 1,200 개에 불량 110, 예상 70
                val row = DefectSummaryRowDto("TOTAL", "합계", 1200, 110, 20, BigDecimal("70.00"))

                // when
                val line = DefectRateCalculator.calculate(row)

                // then: 110/1200 = 0.09166.. , 70/1200 = 0.05833.. , 40/1200 = 0.03333..
                assertThat(line.defectRate).isEqualByComparingTo("0.0917")
                assertThat(line.expectedDefectRate).isEqualByComparingTo("0.0583")
                assertThat(line.rateGap).isEqualByComparingTo("0.0333")
                assertThat(line.expectedDefectQty).isEqualByComparingTo("70.0")
                assertThat(line.startupScrapQty).isEqualTo(20)
            }

            @Test
            fun `차이는 반올림한 두 비율의 차가 아니라 수량의 차로 낸다`() {
                // given: 1/3 과 1/6 을 각각 반올림해 빼면 0.3333 - 0.1667 = 0.1666 이 되지만 참값은 0.16666.. 이다
                val row = DefectSummaryRowDto("eq01", "1호기", 6, 2, 0, BigDecimal("1"))

                // when & then
                assertThat(DefectRateCalculator.calculate(row).rateGap).isEqualByComparingTo("0.1667")
            }

            @Test
            fun `예상이 비어 있으면 예상 불량률과 차이도 비운다`() {
                // given: 불량 유형으로 묶은 줄(DEF-04)
                val row = DefectSummaryRowDto("SHORT", "미성형", 1200, 60, 0, null)

                // when
                val line = DefectRateCalculator.calculate(row)

                // then
                assertThat(line.defectRate).isEqualByComparingTo("0.0500")
                assertThat(line.expectedDefectQty).isNull()
                assertThat(line.expectedDefectRate).isNull()
                assertThat(line.rateGap).isNull()
            }

            @Test
            fun `만든 수량이 0 이면 비율을 모두 비운다`() {
                // given: 실적이 다시 계산되기 전에 불량이 먼저 왔다
                val row = DefectSummaryRowDto("eq03", "3호기", 0, 5, 0, BigDecimal.ZERO)

                // when
                val line = DefectRateCalculator.calculate(row)

                // then
                assertThat(line.defectQty).isEqualTo(5)
                assertThat(line.defectRate).isNull()
                assertThat(line.expectedDefectQty).isNull()
                assertThat(line.expectedDefectRate).isNull()
                assertThat(line.rateGap).isNull()
            }

            @Test
            fun `예상 불량 수는 소수 첫째 자리까지 반올림한다`() {
                // given: 333 x (1 - 0.95) = 16.65
                val row = DefectSummaryRowDto("eq03", "3호기", 333, 20, 0, BigDecimal("16.65"))

                // when & then
                assertThat(DefectRateCalculator.calculate(row).expectedDefectQty).isEqualByComparingTo("16.7")
            }
        }
    }
}
