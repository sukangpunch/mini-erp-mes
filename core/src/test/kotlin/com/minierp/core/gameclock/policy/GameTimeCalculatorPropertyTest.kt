package com.minierp.core.gameclock.policy

import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.domain.GameClockChange
import io.kotest.common.ExperimentalKotest
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

/**
 * 게임 시각이 어떤 바꾸기의 순서에서도 튀지 않는지 무작위로 확인한다(CLK-01, CLK-02). 고른 예는 GameTimeCalculatorUnitTest 에 있다.
 * 실패하면 kotest 가 그 시드를 알려 준다. 시드를 PropTestConfig(seed = …) 에 넣으면 같은 입력이 다시 나온다.
 */
class GameTimeCalculatorPropertyTest {

    @Nested
    @DisplayName("gameTimeAt - 그 실제 시각의 게임 시각을 계산한다")
    inner class GameTimeAt {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `바꾸는 순간 앞뒤의 게임 시각이 같다`() = check { history ->
                // given: 무작위의 바꾸기는 histories 가 만든다
                // when & then: 새 줄의 기준 게임 시각은 앞 줄로 계산한 그 순간의 값이다
                history.zipWithNext().forEach { (before, after) ->
                    assertThat(GameTimeCalculator.gameTimeAt(after, after.baseReal))
                        .isEqualTo(GameTimeCalculator.gameTimeAt(before, after.baseReal))
                }
            }

            @Test
            fun `실제 시각이 흐르면 게임 시각은 뒤로 가지 않는다`() = check { history ->
                // given: 처음부터 마지막 바꾸기의 1시간 뒤까지 1분마다 본다
                val reals = generateSequence(history.first().baseReal) { it.plusMinutes(1) }
                    .takeWhile { it <= history.last().baseReal.plusHours(1) }
                    .toList()

                // when: 그때마다 쓰고 있던 줄로 계산한다
                val games = reals.map { real -> GameTimeCalculator.gameTimeAt(history.last { it.baseReal <= real }, real) }

                // then
                assertThat(games.zipWithNext()).allSatisfy { (earlier, later) -> assertThat(later).isAfterOrEqualTo(earlier) }
            }

            @Test
            fun `따라잡는 시계는 실제 시각을 넘지 않고 닿은 뒤로는 배속 1 로 간 것과 같다`() = runBlocking {
                checkAll(ITERATIONS, catchUps) { (change, minutesLater) ->
                    // given: 무작위의 따라잡는 시계와 닿은 순간에 적을 배속 1 의 줄
                    val meetsAt = checkNotNull(GameTimeCalculator.meetsRealAt(change))
                    val settled = GameClockChange(2L, ClockChangeType.SPEED, meetsAt, meetsAt, speed = 1)
                    val real = change.baseReal.plusMinutes(minutesLater)

                    // when
                    val game = GameTimeCalculator.gameTimeAt(change, real)

                    // then
                    assertThat(game).isBeforeOrEqualTo(real)
                    if (real >= meetsAt) assertThat(game).isEqualTo(GameTimeCalculator.gameTimeAt(settled, real))
                }
                Unit
            }

            @Test
            @OptIn(ExperimentalKotest::class)
            fun `무작위 입력이 바꾸기의 종류를 모두 지나간다`() {
                // given: 위의 속성들이 쉬운 입력만 보고 통과하지 않았는지 본다. 같은 입력이 나오게 시드를 고정한다
                val seen = mutableMapOf<String, Int>()

                // when
                runBlocking {
                    checkAll(ITERATIONS, PropTestConfig(seed = COVERAGE_SEED), histories) { history ->
                        history.drop(1).forEach { seen.merge(it.changeType.name, 1, Int::plus) }
                        if (history.zipWithNext().any { (a, b) -> a.changeType == ClockChangeType.PAUSE && b.changeType != ClockChangeType.RESUME }) {
                            seen.merge("멈춘 채 배속 바꾸기", 1, Int::plus)
                        }
                    }
                }

                // then: 경우마다 적어도 1% 는 나온다
                assertThat(seen.keys).containsExactlyInAnyOrder("SPEED", "PAUSE", "RESUME", "멈춘 채 배속 바꾸기")
                assertThat(seen.values).allSatisfy { assertThat(it).isGreaterThanOrEqualTo(ITERATIONS / 100) }
            }
        }
    }

    private fun check(property: (List<GameClockChange>) -> Unit) = runBlocking {
        checkAll(ITERATIONS, histories) { property(it) }
        Unit
    }

    companion object {
        private const val ITERATIONS = 1_000
        private const val COVERAGE_SEED = 20261203L
        private val START_REAL: LocalDateTime = LocalDateTime.of(2026, 12, 3, 10, 0)
        private val START_GAME: LocalDateTime = LocalDateTime.of(2026, 7, 1, 6, 0)
        private val CHANGE_TYPES = listOf(ClockChangeType.SPEED, ClockChangeType.PAUSE, ClockChangeType.RESUME)

        // 시작한 뒤 바꾸기 0 ~ 8 번. 바꿀 때마다 그 순간의 게임 시각을 새 기준으로 적는다(GameClock 이 하는 것과 같다)
        private val histories = arbitrary {
            val start = GameClockChange(1L, ClockChangeType.START, START_REAL, START_GAME, Arb.long(1L..5_000L).bind())
            Arb.list(Arb.element(CHANGE_TYPES), 0..8).bind().foldIndexed(listOf(start)) { index, history, changeType ->
                val before = history.last()
                val real = before.baseReal.plusSeconds(Arb.long(0L..7_200L).bind()).plusNanos(Arb.int(0..999).bind() * 1_000_000L)
                val speed = if (changeType == ClockChangeType.SPEED) Arb.long(1L..5_000L).bind() else before.speed
                history + GameClockChange(index + 2L, changeType, real, GameTimeCalculator.gameTimeAt(before, real), speed)
            }
        }

        // 1초에서 300일까지 뒤처진 따라잡는 시계와, 시작한 뒤 몇 분에 볼지
        private val catchUps = arbitrary {
            val behindSeconds = Arb.long(1L..300L * 86_400).bind()
            val change = GameClockChange(1L, ClockChangeType.CATCH_UP, START_REAL, START_REAL.minusSeconds(behindSeconds), Arb.long(2L..5_000L).bind())
            change to Arb.long(0L..10L * 24 * 60).bind()
        }
    }
}
