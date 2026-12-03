package com.minierp.core.gameclock.policy

import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.dto.internal.DueJobDto
import io.kotest.common.ExperimentalKotest
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.choose
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.Duration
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

            @Test
            @OptIn(ExperimentalKotest::class)
            fun `무작위 입력이 결과가 갈리는 경우를 모두 지나간다`() {
                // given: 위의 속성들이 쉬운 입력만 보고 통과하지 않았는지 본다. 같은 입력이 나오게 시드를 고정한다
                val seen = mutableMapOf<String, Int>()

                // when
                runBlocking {
                    checkAll(ITERATIONS, PropTestConfig(seed = COVERAGE_SEED), wakes) { (startedAt, wakeTimes) ->
                        cases(startedAt, wakeTimes).forEach { seen.merge(it, 1, Int::plus) }
                    }
                }

                // then: 경우마다 적어도 1% 는 나온다
                assertThat(seen.keys).containsExactlyInAnyOrderElementsOf(CASES)
                assertThat(seen.values).allSatisfy { assertThat(it).isGreaterThanOrEqualTo(ITERATIONS / 100) }
            }
        }
    }

    // 입력이 어느 경우에 드는지 입력만으로 가른다. 계산의 결과로 가르면 계산이 틀려도 경우를 맞게 센 것처럼 보인다
    private fun cases(
        startedAt: LocalDateTime,
        wakeTimes: List<LocalDateTime>,
    ): List<String> {
        val boundaries = SHIFT_ENDS + PLAN_AT
        val gaps = (listOf(startedAt) + wakeTimes).zipWithNext { earlier, later -> Duration.between(earlier, later) }

        return buildList {
            add(if (wakeTimes.size == 1) "한 번에 깨움" else "나눠 깨움")
            if (startedAt.toLocalTime() in boundaries) add("경계와 같은 시각에 시작")
            if (wakeTimes.any { it.toLocalTime() in boundaries }) add("경계와 같은 시각에 깨움")
            if (gaps.any { it.isZero }) add("같은 시각에 다시 깨움")
            if (gaps.any { it >= Duration.ofDays(1) }) add("하루 넘게 밀림")
        }
    }

    companion object {
        private const val ITERATIONS = 500
        private const val COVERAGE_SEED = 20261203L
        private val CASES = listOf("한 번에 깨움", "나눠 깨움", "경계와 같은 시각에 시작", "경계와 같은 시각에 깨움", "같은 시각에 다시 깨움", "하루 넘게 밀림")
        private val PLAN_AT: LocalTime = LocalTime.of(5, 0)
        private val SHIFT_ENDS = listOf(LocalTime.of(18, 0), LocalTime.of(6, 0))
        private val BASE: LocalDateTime = LocalDateTime.of(2026, 7, 1, 0, 0)

        // 하루 안의 분. 아무 분에서 고르면 경계(05:00, 06:00, 18:00)와 같은 시각이 1,440 번에 3 번뿐이라 다섯에 하나는 경계에서 고른다
        private val minuteOfDay = Arb.choose(1 to Arb.element(300L, 360L, 1_080L), 4 to Arb.long(0L..1_439L))

        // 시작 시각은 첫날의 한 분, 깨우는 시각은 그날부터 열흘 안의 1 ~ 30 번. 시작보다 앞선 깨움은 시작 시각에 깨운 것으로 둔다
        private val wakes = arbitrary {
            val startedAt = BASE.plusMinutes(minuteOfDay.bind())
            val wakeTimes = Arb.list(arbitrary { BASE.plusDays(Arb.long(0L..10L).bind()).plusMinutes(minuteOfDay.bind()) }, 1..30).bind()
                .map { maxOf(it, startedAt) }
                .sorted()
            startedAt to wakeTimes
        }
    }
}
