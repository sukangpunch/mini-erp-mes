package com.minierp.core.planning.policy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.LocalDate
import java.time.LocalDateTime

/** 작업일(06시 ~ 다음 날 06시)과 달력의 날짜를 오가는 계산을 확인한다. */
class WorkDayUnitTest {

    @Nested
    @DisplayName("dateOf - 그 시각이 속한 작업일을 구한다")
    inner class DateOf {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @ParameterizedTest(name = "{0} → 작업일 {1}")
            @CsvSource(
                // 06시에 작업일이 시작한다
                "2026-11-24T06:00:00, 2026-11-24",
                "2026-11-24T23:59:59, 2026-11-24",
                // 자정을 넘겨도 06시 전이면 전날의 작업일이다
                "2026-11-25T00:00:00, 2026-11-24",
                "2026-11-25T05:59:59, 2026-11-24",
                "2026-11-25T06:00:00, 2026-11-25",
            )
            fun `06시 전의 시각은 전날의 작업일에 속한다`(
                at: LocalDateTime,
                expected: LocalDate,
            ) {
                // given: 값은 표에 있다

                // when & then
                assertThat(WorkDay.dateOf(at)).isEqualTo(expected)
            }
        }
    }

    @Nested
    @DisplayName("startOf, endOf - 작업일의 시작과 끝을 구한다")
    inner class StartAndEnd {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @ParameterizedTest(name = "작업일 {0} 은 {1} 에 시작해 {2} 에 끝난다")
            @CsvSource(
                "2026-11-24, 2026-11-24T06:00:00, 2026-11-25T06:00:00",
                // 금요일 작업일은 토요일 06시에 끝난다
                "2026-11-27, 2026-11-27T06:00:00, 2026-11-28T06:00:00",
            )
            fun `작업일은 그날 06시에 시작해 다음 날 06시에 끝난다`(
                workDate: LocalDate,
                start: LocalDateTime,
                end: LocalDateTime,
            ) {
                // given: 값은 표에 있다

                // when & then
                assertThat(WorkDay.startOf(workDate)).isEqualTo(start)
                assertThat(WorkDay.endOf(workDate)).isEqualTo(end)
            }
        }
    }
}
