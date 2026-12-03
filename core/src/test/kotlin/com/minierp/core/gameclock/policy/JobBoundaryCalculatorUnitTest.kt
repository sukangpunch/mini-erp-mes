package com.minierp.core.gameclock.policy

import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.dto.internal.DueJobDto
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.LocalTime

/** 시나리오 CLK-04 ~ CLK-06 의 경계를 그대로 확인한다. 어떻게 나눠 불러도 같은지는 JobBoundaryCalculatorPropertyTest 에 있다. */
class JobBoundaryCalculatorUnitTest {

    @Nested
    @DisplayName("dueJobs - 지나간 경계의 일을 돌 순서로 꺼낸다")
    inner class DueJobs {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `밀린 경계를 시각 순으로 꺼내고 같은 시각이면 교대 마감이 출하보다 먼저다`() {
                // given: CLK-06-1. 계획은 07-02 05:00, 교대 마감과 출하는 07-02 18:00 까지 끝났다
                val jobTypeToLastDoneAt = mapOf(
                    JobType.PLAN to at(7, 2, 5, 0),
                    JobType.SHIFT_CLOSE to at(7, 2, 18, 0),
                    JobType.SHIPMENT to at(7, 2, 18, 0),
                )

                // when: 07-03 06:10 에 깨어난다
                val due = JobBoundaryCalculator.dueJobs(jobTypeToLastDoneAt, startedAt = at(7, 1, 0, 0), until = at(7, 3, 6, 10), PLAN_AT, SHIFT_ENDS)

                // then
                assertThat(due).containsExactly(
                    DueJobDto(JobType.PLAN, at(7, 3, 5, 0)),
                    DueJobDto(JobType.SHIFT_CLOSE, at(7, 3, 6, 0)),
                    DueJobDto(JobType.SHIPMENT, at(7, 3, 6, 0)),
                )
            }

            @Test
            fun `일마다 끝난 곳이 달라도 그 일의 다음 경계부터 꺼낸다`() {
                // given: 계획은 07-03 05:00 까지, 교대 마감과 출하는 07-02 18:00 까지 끝났다
                val jobTypeToLastDoneAt = mapOf(
                    JobType.PLAN to at(7, 3, 5, 0),
                    JobType.SHIFT_CLOSE to at(7, 2, 18, 0),
                    JobType.SHIPMENT to at(7, 2, 18, 0),
                )

                // when
                val due = JobBoundaryCalculator.dueJobs(jobTypeToLastDoneAt, startedAt = at(7, 1, 0, 0), until = at(7, 3, 6, 10), PLAN_AT, SHIFT_ENDS)

                // then
                assertThat(due).containsExactly(DueJobDto(JobType.SHIFT_CLOSE, at(7, 3, 6, 0)), DueJobDto(JobType.SHIPMENT, at(7, 3, 6, 0)))
            }

            @Test
            fun `한 번도 돌지 않았으면 시계가 시작한 시각의 경계부터 꺼낸다`() {
                // given: 시계가 07-03 05:00 에 시작했고 끝난 일이 없다

                // when
                val due = JobBoundaryCalculator.dueJobs(emptyMap(), startedAt = at(7, 3, 5, 0), until = at(7, 3, 6, 0), PLAN_AT, SHIFT_ENDS)

                // then: 시작한 시각과 같은 경계도 돈다
                assertThat(due).containsExactly(
                    DueJobDto(JobType.PLAN, at(7, 3, 5, 0)),
                    DueJobDto(JobType.SHIFT_CLOSE, at(7, 3, 6, 0)),
                    DueJobDto(JobType.SHIPMENT, at(7, 3, 6, 0)),
                )
            }

            @Test
            fun `아직 닿지 않은 경계는 꺼내지 않는다`() {
                // given: 07-03 06:00 의 일까지 끝났다
                val jobTypeToLastDoneAt = JobType.entries.associateWith { at(7, 3, 6, 0) }

                // when: 07-03 17:59 에 깨어난다
                val due = JobBoundaryCalculator.dueJobs(jobTypeToLastDoneAt, startedAt = at(7, 1, 0, 0), until = at(7, 3, 17, 59), PLAN_AT, SHIFT_ENDS)

                // then
                assertThat(due).isEmpty()
            }

            @Test
            fun `사흘을 한 번에 꺼내면 계획 셋, 교대 마감 여섯, 출하 여섯이다`() {
                // given: CLK-06-3. 07-01 00:00 에 시작해 끝난 일이 없다

                // when: 07-04 00:00 에 한 번 깨어난다
                val due = JobBoundaryCalculator.dueJobs(emptyMap(), startedAt = at(7, 1, 0, 0), until = at(7, 4, 0, 0), PLAN_AT, SHIFT_ENDS)

                // then
                assertThat(due.groupingBy { it.jobType }.eachCount())
                    .isEqualTo(mapOf(JobType.PLAN to 3, JobType.SHIFT_CLOSE to 6, JobType.SHIPMENT to 6))
            }
        }
    }

    companion object {
        private val PLAN_AT: LocalTime = LocalTime.of(5, 0)
        private val SHIFT_ENDS = listOf(LocalTime.of(18, 0), LocalTime.of(6, 0))

        private fun at(
            month: Int,
            dayOfMonth: Int,
            hour: Int,
            minute: Int,
        ): LocalDateTime = LocalDateTime.of(2026, month, dayOfMonth, hour, minute)
    }
}
