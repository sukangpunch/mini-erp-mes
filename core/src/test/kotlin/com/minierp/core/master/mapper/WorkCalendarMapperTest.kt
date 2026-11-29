package com.minierp.core.master.mapper

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate

/** 근무일을 읽는 SQL 을 실제 Oracle 에서 확인한다. 2026-11-23 은 월요일이다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class WorkCalendarMapperTest {

    @Autowired
    lateinit var workCalendarMapper: WorkCalendarMapper

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Nested
    @DisplayName("findWorkingDatesAfter - 그날 뒤의 근무일을 읽는다")
    inner class FindWorkingDatesAfter {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그날은 빼고 그 뒤의 근무일만 날짜의 순서로 돌려준다`() {
                // given: 11-23(월) ~ 11-30(월). 주말은 쉬는 날로 들어가고 수요일을 쉬는 날로 바꾼다
                masterFixture.근무_달력(day(23), day(30))
                masterFixture.쉬는_날(day(25))

                // when
                val dates = workCalendarMapper.findWorkingDatesAfter(day(23))

                // then
                assertThat(dates).containsExactly(day(24), day(26), day(27), day(30))
            }

            @Test
            fun `달력에 그 뒤의 날이 없으면 빈 목록을 돌려준다`() {
                // given
                masterFixture.근무_달력(day(23), day(24))

                // when & then
                assertThat(workCalendarMapper.findWorkingDatesAfter(day(24))).isEmpty()
            }
        }
    }

    private fun day(dayOfMonth: Int): LocalDate = LocalDate.of(2026, 11, dayOfMonth)
}
