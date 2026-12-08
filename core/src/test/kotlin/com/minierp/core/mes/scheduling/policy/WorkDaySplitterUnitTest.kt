package com.minierp.core.mes.scheduling.policy

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.domain.WorkingDays
import com.minierp.core.mes.scheduling.exception.SchedulingErrorCode.NO_SLOT_IN_WORK_CALENDAR
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.tuple
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 지시 수량을 작업일마다의 작업지시로 나누는 계산을 확인한다. 시나리오 PLAN-06 ~ PLAN-08 의 시각과 수량을 그대로 옮겼다.
 * 금형은 2칸, 사이클은 45초다. 한 시간에 160개, 한 작업일(24시간)에 3,840개가 나온다.
 */
class WorkDaySplitterUnitTest {

    @Nested
    @DisplayName("split - 지시 수량을 작업일마다의 작업지시로 나눈다")
    inner class Split {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `한 작업일에 끝나면 작업지시가 하나다`() {
                // given: 2,042개는 1,021사이클, 12시간 45분 45초다

                // when: 화요일 06시에 셋업부터 시작한다
                val slots = split(startAt = at(24, 6, 0), plannedQty = 2042, needsSetup = true)

                // then: 셋업 1시간 뒤 07시부터 생산해 19:45:45 에 끝난다
                assertThat(slots).extracting("workDate", "startAt", "endAt", "qty")
                    .containsExactly(tuple(day(24), at(24, 6, 0), at(24, 19, 45, 45), 2042L))
            }

            @Test
            fun `한 작업일을 넘으면 다음 작업일에 이어지고 수량의 합이 지시 수량이다`() {
                // given: 10,206개는 5,103사이클이다

                // when
                val slots = split(startAt = at(24, 6, 0), plannedQty = 10206, needsSetup = true)

                // then: 첫날은 셋업 때문에 23시간만 생산한다. 둘째 날부터는 셋업이 없다
                assertThat(slots).extracting("workDate", "startAt", "endAt", "qty").containsExactly(
                    tuple(day(24), at(24, 6, 0), at(25, 6, 0), 3680L),
                    tuple(day(25), at(25, 6, 0), at(26, 6, 0), 3840L),
                    tuple(day(26), at(26, 6, 0), at(26, 22, 47, 15), 2686L),
                )
                assertThat(slots.sumOf { it.qty }).isEqualTo(10206)
            }

            @Test
            fun `작업일의 중간에 시작해도 06시에서 끊는다`() {
                // given: 설비가 화요일 20시에 빈다

                // when
                val slots = split(startAt = at(24, 20, 0), plannedQty = 2042, needsSetup = true)

                // then: 첫 작업지시는 수요일 새벽에 끝나지만 작업일은 화요일이다
                assertThat(slots).extracting("workDate", "startAt", "endAt", "qty").containsExactly(
                    tuple(day(24), at(24, 20, 0), at(25, 6, 0), 1440L),
                    tuple(day(25), at(25, 6, 0), at(25, 9, 45, 45), 602L),
                )
            }

            @Test
            fun `자정을 넘겨 끝나도 06시 전이면 같은 작업일의 작업지시 하나다`() {
                // given: 화요일 12시에 셋업 없이 시작하면 수요일 00:45:45 에 끝난다

                // when
                val slots = split(startAt = at(24, 12, 0), plannedQty = 2042, needsSetup = false)

                // then
                assertThat(slots).extracting("workDate", "startAt", "endAt", "qty")
                    .containsExactly(tuple(day(24), at(24, 12, 0), at(25, 0, 45, 45), 2042L))
            }

            @Test
            fun `주말을 사이에 두고 이어지며 셋업은 다시 하지 않는다`() {
                // given: 금요일 06시에 시작한 5,000개. 금요일 작업일은 토요일 06시에 끝난다

                // when
                val slots = split(startAt = at(27, 6, 0), plannedQty = 5000, needsSetup = true)

                // then: 나머지 1,320개(660사이클, 8시간 15분)는 월요일 06시부터다
                assertThat(slots).extracting("workDate", "startAt", "endAt", "qty").containsExactly(
                    tuple(day(27), at(27, 6, 0), at(28, 6, 0), 3680L),
                    tuple(day(30), at(30, 6, 0), at(30, 14, 15, 0), 1320L),
                )
            }

            @Test
            fun `시작 시각이 쉬는 날에 걸리면 다음 근무일의 06시부터다`() {
                // given: 설비의 마지막 작업이 토요일 06시에 끝났다. 토요일은 근무일이 아니다

                // when
                val slots = split(startAt = at(28, 6, 0), plannedQty = 320, needsSetup = false)

                // then
                assertThat(slots).extracting("workDate", "startAt").containsExactly(tuple(day(30), at(30, 6, 0)))
            }

            @Test
            fun `작업일에 남은 시간이 셋업과 사이클 한 번에 못 미치면 다음 작업일의 06시부터다`() {
                // given: 수요일 05:30 에 빈다. 화요일 작업일이 30분 남았고 셋업은 60분이다

                // when
                val slots = split(startAt = at(25, 5, 30), plannedQty = 320, needsSetup = true)

                // then: 화요일 작업일에는 작업지시를 만들지 않는다. 수요일에 셋업 1시간과 생산 2시간이다
                assertThat(slots).extracting("workDate", "startAt", "endAt", "qty")
                    .containsExactly(tuple(day(25), at(25, 6, 0), at(25, 9, 0), 320L))
            }

            @Test
            fun `남은 시간이 셋업과 사이클 한 번에 꼭 맞으면 그 작업일에 한 사이클을 돈다`() {
                // given: 수요일 04:59:15 에 빈다. 화요일 작업일이 60분 45초 남았다

                // when
                val slots = split(startAt = at(25, 4, 59, 15), plannedQty = 320, needsSetup = true)

                // then: 한 사이클(2개)만 돌고 나머지 318개는 수요일 작업일이다
                assertThat(slots).extracting("workDate", "startAt", "endAt", "qty").containsExactly(
                    tuple(day(24), at(25, 4, 59, 15), at(25, 6, 0), 2L),
                    tuple(day(25), at(25, 6, 0), at(25, 7, 59, 15), 318L),
                )
            }

            @Test
            fun `소수가 있는 사이클 타임도 밀리초까지 계산한다`() {
                // given: 사이클이 39.5초다. 100사이클은 3,950초, 1시간 5분 50초다

                // when
                val slots = split(startAt = at(24, 6, 0), plannedQty = 200, needsSetup = false, cycleTimeSec = "39.5")

                // then
                assertThat(slots).extracting("endAt", "qty").containsExactly(tuple(at(24, 7, 5, 50), 200L))
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `근무 달력의 끝까지 채워도 다 넣지 못하면 계획할 수 없다`() {
                // given: 달력에 금요일(11-27) 하루만 있다. 하루에 3,680개가 한도다
                val onlyFriday = WorkingDays(listOf(day(27)))

                // when & then
                assertThatThrownBy { split(startAt = at(27, 6, 0), plannedQty = 5000, needsSetup = true, workingDays = onlyFriday) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(NO_SLOT_IN_WORK_CALENDAR)
            }

            @Test
            fun `사이클 타임이 0 이하면 받지 않는다`() {
                // given: 0 으로는 나눌 수 없다. 스키마의 검사 제약이 막는 값이지만 계산도 스스로 확인한다

                // when & then
                assertThatThrownBy { split(startAt = at(24, 6, 0), plannedQty = 2042, needsSetup = true, cycleTimeSec = "0") }
                    .isInstanceOf(IllegalArgumentException::class.java)
            }

            @Test
            fun `칸 수가 1보다 작으면 받지 않는다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertThatThrownBy {
                    WorkDaySplitter.split(at(24, 6, 0), plannedQty = 2042, cavityCount = 0, BigDecimal("45"), needsSetup = true, setupMinutes = 60, WEEKDAYS)
                }.isInstanceOf(IllegalArgumentException::class.java)
            }

            @Test
            fun `지시 수량이 칸 수의 배수가 아니면 받지 않는다`() {
                // given: 2칸 금형으로 2,041개는 찍을 수 없다. 지시 수량의 계산이 배수로 올려서 넘겨야 한다

                // when & then
                assertThatThrownBy { split(startAt = at(24, 6, 0), plannedQty = 2041, needsSetup = true) }
                    .isInstanceOf(IllegalArgumentException::class.java)
            }
        }
    }

    private fun split(
        startAt: LocalDateTime,
        plannedQty: Long,
        needsSetup: Boolean,
        cycleTimeSec: String = "45",
        workingDays: WorkingDays = WEEKDAYS,
    ) = WorkDaySplitter.split(
        earliestStart = startAt,
        plannedQty = plannedQty,
        cavityCount = 2,
        cycleTimeSec = BigDecimal(cycleTimeSec),
        needsSetup = needsSetup,
        setupMinutes = 60,
        workingDays = workingDays,
    )

    companion object {
        // 2026-11-23(월) ~ 12-04(금)의 평일. 11-28, 29 는 주말이다
        private val WEEKDAYS = WorkingDays((23..27).map { day(it) } + (30..30).map { day(it) } + (1..4).map { LocalDate.of(2026, 12, it) })

        private fun day(dayOfMonth: Int): LocalDate = LocalDate.of(2026, 11, dayOfMonth)

        private fun at(
            dayOfMonth: Int,
            hour: Int,
            minute: Int,
            second: Int = 0,
        ): LocalDateTime = LocalDateTime.of(2026, 11, dayOfMonth, hour, minute, second)
    }
}
