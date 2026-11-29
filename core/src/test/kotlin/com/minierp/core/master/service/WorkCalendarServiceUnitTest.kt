package com.minierp.core.master.service

import com.minierp.core.master.mapper.WorkCalendarMapper
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** 근무 달력 서비스의 로직을 매퍼 없이 확인한다. SQL 은 WorkCalendarMapperTest 가 본다. */
class WorkCalendarServiceUnitTest {

    private val workCalendarMapper = mockk<WorkCalendarMapper>()
    private val workCalendarService = WorkCalendarService(workCalendarMapper)

    @Nested
    @DisplayName("findWorkingDaysAfter - 그날 뒤의 근무일들을 읽는다")
    inner class FindWorkingDaysAfter {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `읽은 날짜들로 다음 근무일을 찾을 수 있는 값을 만들어 돌려준다`() {
                // given: 11-23(월) 뒤의 근무일이 화요일과 목요일이다
                every { workCalendarMapper.findWorkingDatesAfter(day(23)) } returns listOf(day(24), day(26))

                // when
                val workingDays = workCalendarService.findWorkingDaysAfter(day(23))

                // then
                assertThat(workingDays.nextAfter(day(23))).isEqualTo(day(24))
                assertThat(workingDays.nextAfter(day(24))).isEqualTo(day(26))
                assertThat(workingDays.nextAfter(day(26))).isNull()
            }
        }
    }

    private fun day(dayOfMonth: Int): LocalDate = LocalDate.of(2026, 11, dayOfMonth)
}
