package com.minierp.core.gameclock.policy

import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.domain.GameClockChange
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

/** 시나리오 CLK-01, CLK-02 의 숫자를 그대로 확인한다. 어떤 입력에서도 지켜야 하는 것은 GameTimeCalculatorPropertyTest 에 있다. */
class GameTimeCalculatorUnitTest {

    @Nested
    @DisplayName("gameTimeAt - 그 실제 시각의 게임 시각을 계산한다")
    inner class GameTimeAt {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `배속 1 이면 실제로 흐른 만큼 흐른다`() {
                // given: 실제 10:00 = 게임 07-01 06:00
                val change = change(ClockChangeType.START, real(10, 0), game(7, 1, 6, 0), speed = 1)

                // when & then
                assertThat(GameTimeCalculator.gameTimeAt(change, real(10, 10))).isEqualTo(game(7, 1, 6, 10))
            }

            @Test
            fun `배속 60 이면 실제 1분에 게임 1시간이 흐른다`() {
                // given: CLK-01-1. 실제 10:10 에 배속을 60 으로 바꿨다. 그 순간 게임 시각은 06:10 이다
                val change = change(ClockChangeType.SPEED, real(10, 10), game(7, 1, 6, 10), speed = 60)

                // when & then
                assertThat(GameTimeCalculator.gameTimeAt(change, real(10, 11))).isEqualTo(game(7, 1, 7, 10))
            }

            @Test
            fun `멈춘 동안은 멈춘 시각에 머문다`() {
                // given: CLK-01-2. 실제 10:10 에 멈췄다
                val change = change(ClockChangeType.PAUSE, real(10, 10), game(7, 1, 6, 10), speed = 1)

                // when & then
                assertThat(GameTimeCalculator.gameTimeAt(change, real(10, 40))).isEqualTo(game(7, 1, 6, 10))
            }

            @Test
            fun `다시 가면 다시 간 순간부터 흐르고 멈췄던 만큼 늦다`() {
                // given: CLK-01-2. 10:40 에 다시 갔다
                val change = change(ClockChangeType.RESUME, real(10, 40), game(7, 1, 6, 10), speed = 1)

                // when & then: 실제 10:50 에 게임 06:20. 실제보다 30분 늦다
                assertThat(GameTimeCalculator.gameTimeAt(change, real(10, 50))).isEqualTo(game(7, 1, 6, 20))
            }

            @Test
            fun `따라잡는 동안은 배속대로 흐른다`() {
                // given: CLK-02-1. 실제 12-03 10:00 = 게임 05-03 10:00, 배속 1,000
                val change = change(ClockChangeType.CATCH_UP, real(10, 0), game(5, 3, 10, 0), speed = 1_000)

                // when & then: 1,800 초 x 1,000 = 20일 20시간
                assertThat(GameTimeCalculator.gameTimeAt(change, real(10, 30))).isEqualTo(game(5, 24, 6, 0))
            }

            @Test
            fun `따라잡는 시계는 실제 시각에 닿으면 넘지 않는다`() {
                // given: CLK-02-2. 위와 같다. 식대로면 실제 16:00 에 2027-01-08 10:00 이다
                val change = change(ClockChangeType.CATCH_UP, real(10, 0), game(5, 3, 10, 0), speed = 1_000)

                // when & then
                assertThat(GameTimeCalculator.gameTimeAt(change, real(16, 0))).isEqualTo(real(16, 0))
            }

            @Test
            fun `실제 시각이 기준보다 앞으로 돌아가도 게임 시각은 기준보다 이르지 않다`() {
                // given: 서버의 시계가 맞춰지며 잠깐 뒤로 갔다
                val change = change(ClockChangeType.START, real(10, 0), game(7, 1, 6, 0), speed = 1)

                // when & then
                assertThat(GameTimeCalculator.gameTimeAt(change, real(9, 59))).isEqualTo(game(7, 1, 6, 0))
            }
        }
    }

    @Nested
    @DisplayName("meetsRealAt - 따라잡는 시계가 실제 시각에 닿는 순간을 계산한다")
    inner class MeetsRealAt {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `214일 뒤처진 시계가 배속 1,000 이면 5시간 8분 28초 남짓 뒤에 닿는다`() {
                // given: CLK-02-2. 18,489,600 초 ÷ 999 = 18,508.1081… 초
                val change = change(ClockChangeType.CATCH_UP, real(10, 0), game(5, 3, 10, 0), speed = 1_000)

                // when
                val meetsAt = GameTimeCalculator.meetsRealAt(change)

                // then: 1000분의 1초에서 올림한다. 그 순간의 식은 실제 시각 이상이라 시계는 정확히 실제 시각을 가리킨다
                assertThat(meetsAt).isEqualTo(real(15, 8).plusSeconds(28).plusNanos(109_000_000))
                assertThat(GameTimeCalculator.gameTimeAt(change, checkNotNull(meetsAt))).isEqualTo(meetsAt)
            }

            @Test
            fun `이미 실제 시각 이후에서 시작한 시계는 시작한 순간에 닿은 것이다`() {
                // given
                val change = change(ClockChangeType.CATCH_UP, real(10, 0), real(10, 0), speed = 1_000)

                // when & then
                assertThat(GameTimeCalculator.meetsRealAt(change)).isEqualTo(real(10, 0))
            }

            @Test
            fun `기준이 실제보다 앞서 있으면 실제 시각이 기준에 닿는 순간이다`() {
                // given: 실제 10:00 에 게임 11:00 에서 시작했다. 그동안 시계는 11:00 에 머문다
                val change = change(ClockChangeType.CATCH_UP, real(10, 0), real(11, 0), speed = 1_000)

                // when
                val meetsAt = GameTimeCalculator.meetsRealAt(change)

                // then: 그 전에 배속 1 로 적으면 11:00 에서 10:00 대로 뒤로 간다
                assertThat(meetsAt).isEqualTo(real(11, 0))
                assertThat(GameTimeCalculator.gameTimeAt(change, real(10, 30))).isEqualTo(real(11, 0))
            }

            @Test
            fun `따라잡는 시계가 아니면 닿는 순간이 없다`() {
                // given
                val change = change(ClockChangeType.SPEED, real(10, 0), game(5, 3, 10, 0), speed = 1_000)

                // when & then
                assertThat(GameTimeCalculator.meetsRealAt(change)).isNull()
            }

            @Test
            fun `배속 1 로 따라잡는 시계는 영영 닿지 않는다`() {
                // given
                val change = change(ClockChangeType.CATCH_UP, real(10, 0), game(5, 3, 10, 0), speed = 1)

                // when & then
                assertThat(GameTimeCalculator.meetsRealAt(change)).isNull()
            }
        }
    }

    private fun change(
        changeType: ClockChangeType,
        baseReal: LocalDateTime,
        baseGame: LocalDateTime,
        speed: Long,
    ) = GameClockChange(1L, changeType, baseReal, baseGame, speed)

    companion object {
        private fun real(
            hour: Int,
            minute: Int,
        ): LocalDateTime = LocalDateTime.of(2026, 12, 3, hour, minute)

        private fun game(
            month: Int,
            dayOfMonth: Int,
            hour: Int,
            minute: Int,
        ): LocalDateTime = LocalDateTime.of(2026, month, dayOfMonth, hour, minute)
    }
}
