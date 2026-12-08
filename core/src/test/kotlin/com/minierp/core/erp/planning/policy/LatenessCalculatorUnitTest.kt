package com.minierp.core.erp.planning.policy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.LocalDate

/** 납기의 판정을 확인한다. 시나리오 PLAN-10 의 날짜를 그대로 옮겼다. 납기는 11-27 금요일이다. */
class LatenessCalculatorUnitTest {

    @Nested
    @DisplayName("readyDateAfter - 완제품이 준비되는 날을 구한다")
    inner class ReadyDateAfter {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `마지막 조립 작업일의 다음 날에 준비된다`() {
                // given: 목요일 작업일의 조립은 늦어도 금요일 06시에 끝난다
                val lastAssemblyWorkDate = LocalDate.of(2026, 11, 26)

                // when
                val readyDate = LatenessCalculator.readyDateAfter(lastAssemblyWorkDate)

                // then
                assertThat(readyDate).isEqualTo(LocalDate.of(2026, 11, 27))
            }

            @Test
            fun `금요일 작업일에 끝나면 토요일에 준비된다`() {
                // given: 근무일이 아니어도 달력의 다음 날이다. 금요일 야간조가 토요일 06시에 끝난다
                val lastAssemblyWorkDate = LocalDate.of(2026, 11, 27)

                // when
                val readyDate = LatenessCalculator.readyDateAfter(lastAssemblyWorkDate)

                // then
                assertThat(readyDate).isEqualTo(LocalDate.of(2026, 11, 28))
            }
        }
    }

    @Nested
    @DisplayName("lateDays - 며칠 늦는지 센다")
    inner class LateDays {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @ParameterizedTest(name = "준비되는 날 {0}, 납기 {1} → {2}일 늦음")
            @CsvSource(
                // 납기 전날에 준비된다. 늦지 않는다
                "2026-11-26, 2026-11-27, 0",
                // 납기일에 준비된다. 맞춘 것이다
                "2026-11-27, 2026-11-27, 0",
                // 납기일의 작업일에 조립이 끝나 다음 날 준비된다
                "2026-11-28, 2026-11-27, 1",
                // 납기가 지난 주문을 재고로 채웠다. 계획한 날에 준비된다
                "2026-11-23, 2026-11-20, 3",
                // 달과 해를 넘겨도 달력의 날수다
                "2027-01-02, 2026-12-30, 3",
            )
            fun `준비되는 날이 납기보다 뒤면 그 차이만큼 늦고 아니면 0 이다`(
                readyDate: LocalDate,
                dueDate: LocalDate,
                expected: Long,
            ) {
                // given: 값은 표에 있다

                // when
                val lateDays = LatenessCalculator.lateDays(readyDate, dueDate)

                // then
                assertThat(lateDays).isEqualTo(expected)
            }
        }
    }
}
