package com.minierp.core.gameclock.policy

import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.dto.internal.DueJobDto
import io.kotest.property.Arb
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * 경비원을 어떤 간격으로 깨워도 경계마다 한 번씩 시각 순으로 도는지 무작위로 확인한다(CLK-06-3).
 * 실패하면 kotest 가 그 시드를 알려 준다. 시드를 PropTestConfig(seed = …) 에 넣으면 같은 입력이 다시 나온다.
 */
class JobBoundaryCalculatorPropertyTest {

    @Nested
    @DisplayName("dueJobs - 지나간 경계의 일을 돌 순서로 꺼낸다")
    inner class DueJobs {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `여러 번 나눠 깨워도 한 번에 깨운 것과 같은 경계를 같은 순서로 돈다`() = runBlocking {
                checkAll(ITERATIONS, wakes) { (startedAt, wakeTimes) ->
                    // given: 한 번에 끝까지 깨운 결과
                    val once = JobBoundaryCalculator.dueJobs(emptyMap(), startedAt, wakeTimes.last(), PLAN_AT, SHIFT_ENDS)

                    // when: 무작위로 나눈 시각마다 깨우고, 꺼낸 일은 모두 끝났다고 적는다
                    val jobTypeToLastDoneAt = mutableMapOf<JobType, LocalDateTime>()
                    val split = wakeTimes.flatMap { until ->
                        JobBoundaryCalculator.dueJobs(jobTypeToLastDoneAt, startedAt, until, PLAN_AT, SHIFT_ENDS)
                            .onEach { jobTypeToLastDoneAt[it.jobType] = it.dueAt }
                    }

                    // then
                    assertThat(split).isEqualTo(once)
                }
                Unit
            }

            @Test
            fun `꺼낸 일은 겹치지 않고 시각 순이며 같은 시각이면 교대 마감이 출하보다 먼저다`() = runBlocking {
                checkAll(ITERATIONS, wakes) { (startedAt, wakeTimes) ->
                    // given: 무작위의 시작 시각과 깨우는 시각

                    // when
                    val due = JobBoundaryCalculator.dueJobs(emptyMap(), startedAt, wakeTimes.last(), PLAN_AT, SHIFT_ENDS)

                    // then
                    assertThat(due).doesNotHaveDuplicates()
                    assertThat(due).isSortedAccordingTo(compareBy<DueJobDto> { it.dueAt }.thenBy { it.jobType.ordinal })
                    assertThat(due).allSatisfy { assertThat(it.dueAt).isBetween(startedAt, wakeTimes.last()) }
                }
                Unit
            }
        }
    }

    companion object {
        private const val ITERATIONS = 500
        private val PLAN_AT: LocalTime = LocalTime.of(5, 0)
        private val SHIFT_ENDS = listOf(LocalTime.of(18, 0), LocalTime.of(6, 0))
        private val BASE: LocalDateTime = LocalDateTime.of(2026, 7, 1, 0, 0)

        // 시작 시각은 하루 안의 아무 분, 깨우는 시각은 그 뒤 열흘 안에서 1 ~ 30 번. 경계와 같은 시각에 깨우는 경우도 나오게 분 단위로 둔다
        private val wakes = arbitrary {
            val startedAt = BASE.plusMinutes(Arb.long(0L..1_439L).bind())
            val wakeTimes = Arb.list(Arb.long(0L..10L * 1_440), 1..30).bind().sorted().map { startedAt.plusMinutes(it) }
            startedAt to wakeTimes
        }
    }
}
