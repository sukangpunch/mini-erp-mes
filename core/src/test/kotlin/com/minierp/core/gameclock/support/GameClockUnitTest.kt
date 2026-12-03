package com.minierp.core.gameclock.support

import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.domain.GameClockChange
import com.minierp.core.gameclock.service.GameClockChangeService
import com.minierp.core.foundation.support.MovableClock
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.concurrent.thread

/** 게임 시계가 저장한 줄로 시각을 내고, 바꿀 때 그 순간의 시각을 새 기준으로 적는지 확인한다(CLK-01 ~ CLK-03). */
class GameClockUnitTest {

    private val gameClockChangeService = mockk<GameClockChangeService>()
    private val realClock = MovableClock(real(10, 0))

    @Nested
    @DisplayName("now - 게임 시각을 돌려준다")
    inner class Now {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `다시 켜면 저장한 마지막 줄로 이어 가고 꺼져 있던 동안도 흐른 것으로 친다`() {
                // given: CLK-03-1. 실제 10:00 = 게임 07-01 06:00, 배속 1 로 돌다가 꺼졌다. 10:20 에 다시 켠다
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.START, real(10, 0), game(6, 0), 1)
                realClock.moveTo(real(10, 20))

                // when & then
                assertThat(clock(autoStart = false).now()).isEqualTo(game(6, 20))
            }

            @Test
            fun `Clock 으로 물어도 같은 게임 시각이다`() {
                // given: 계획, 실적, 출하는 Clock 으로 지금을 묻는다
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.START, real(10, 0), game(6, 0), 1)
                realClock.moveTo(real(10, 20))

                // when & then
                assertThat(LocalDateTime.now(clock(autoStart = false))).isEqualTo(game(6, 20))
            }

            @Test
            fun `한 번도 시작하지 않았으면 7개월 전에서 배속 1,000 으로 따라잡기 시작한다`() {
                // given: CLK-02. 실제 12-03 10:00 에 처음 켠다
                every { gameClockChangeService.findLatest() } returns null
                val started = GameClockChange(1, ClockChangeType.CATCH_UP, real(10, 0), LocalDateTime.of(2026, 5, 3, 10, 0), 1_000)
                every { gameClockChangeService.record(ClockChangeType.CATCH_UP, real(10, 0), started.baseGame, 1_000) } returns started

                // when: 처음 물을 때 시작한다
                val clock = clock(autoStart = true)
                val first = clock.now()
                realClock.moveTo(real(10, 30))

                // then
                assertThat(first).isEqualTo(started.baseGame)
                assertThat(clock.now()).isEqualTo(LocalDateTime.of(2026, 5, 24, 6, 0))
            }

            @Test
            fun `따라잡지 않게 했으면 켤 때의 시각에서 정한 배속으로 시작해 실제 5분이 게임 하루다`() {
                // given: CLK-02. 실제 12-03 10:00 에 처음 켠다. 배속 288 로 고정했다
                every { gameClockChangeService.findLatest() } returns null
                val started = GameClockChange(1, ClockChangeType.START, real(10, 0), real(10, 0), 288)
                every { gameClockChangeService.record(ClockChangeType.START, real(10, 0), real(10, 0), 288) } returns started

                // when
                val clock = GameClock(gameClockChangeService, realClock, autoStart = true, speed = 288, catchUpMonths = 0, catchUpSpeed = 1_000)
                val first = clock.now()
                realClock.moveTo(real(10, 5))

                // then
                assertThat(first).isEqualTo(real(10, 0))
                assertThat(clock.now()).isEqualTo(real(10, 0).plusDays(1))
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `시작하지 않았고 스스로 시작하지 않게 했으면 지금을 알 수 없다`() {
                // given: 테스트처럼 시계를 끈 환경이다
                every { gameClockChangeService.findLatest() } returns null

                // when & then
                assertThatThrownBy { clock(autoStart = false).now() }.isInstanceOf(IllegalStateException::class.java)
            }
        }
    }

    @Nested
    @DisplayName("pause, resume - 멈추고 다시 간다")
    inner class PauseAndResume {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `멈춘 동안은 그 시각에 머물고 다시 가면 멈췄던 만큼 늦게 흐른다`() {
                // given: CLK-01-2. 실제 10:00 = 게임 06:00, 배속 1
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.START, real(10, 0), game(6, 0), 1)
                every { gameClockChangeService.record(ClockChangeType.PAUSE, real(10, 10), game(6, 10), 1) } returns
                    GameClockChange(2, ClockChangeType.PAUSE, real(10, 10), game(6, 10), 1)
                every { gameClockChangeService.record(ClockChangeType.RESUME, real(10, 40), game(6, 10), 1) } returns
                    GameClockChange(3, ClockChangeType.RESUME, real(10, 40), game(6, 10), 1)
                val clock = clock(autoStart = false)

                // when: 10:10 에 멈추고 10:40 에 다시 간다
                realClock.moveTo(real(10, 10))
                clock.pause()
                realClock.moveTo(real(10, 40))
                val whilePaused = clock.now()
                clock.resume()

                // then
                assertThat(whilePaused).isEqualTo(game(6, 10))
                realClock.moveTo(real(10, 50))
                assertThat(clock.now()).isEqualTo(game(6, 20))
            }

            @Test
            fun `멈춘 줄을 저장하는 동안 물은 지금은 저장이 끝나기를 기다려 뒤로 가지 않는다`() {
                // given: 실제 10:00 = 게임 06:00, 배속 60. 실제 10:10(게임 16:00)에 멈춘 줄을 저장하는 데 시간이 걸린다
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.START, real(10, 0), game(6, 0), 60)
                val saving = CountDownLatch(1)
                val saved = CountDownLatch(1)
                every { gameClockChangeService.record(ClockChangeType.PAUSE, real(10, 10), game(16, 0), 60) } answers {
                    saving.countDown()
                    saved.await(5, TimeUnit.SECONDS)
                    GameClockChange(2, ClockChangeType.PAUSE, real(10, 10), game(16, 0), 60)
                }
                val clock = clock(autoStart = false)
                realClock.moveTo(real(10, 10))
                val pausing = thread { clock.pause() }
                saving.await(5, TimeUnit.SECONDS)

                // when: 저장하는 동안 실제 10:11 에 지금을 묻는다. 옛 줄로 계산하면 게임 17:00 이다
                realClock.moveTo(real(10, 11))
                val asking = CompletableFuture.supplyAsync { clock.now() }

                // then: 저장이 끝날 때까지 답하지 않고, 끝나면 멈춘 시각을 답한다
                assertThatThrownBy { asking.get(200, TimeUnit.MILLISECONDS) }.isInstanceOf(TimeoutException::class.java)
                saved.countDown()
                pausing.join()
                assertThat(asking.get(5, TimeUnit.SECONDS)).isEqualTo(game(16, 0))
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `따라잡는 동안에는 멈추지 못한다`() {
                // given: CLK-02-3. 7개월 전에서 따라잡는 중이다
                every { gameClockChangeService.findLatest() } returns
                    GameClockChange(1, ClockChangeType.CATCH_UP, real(10, 0), LocalDateTime.of(2026, 5, 3, 10, 0), 1_000)

                // when & then: 다시 갈 때의 줄이 배속 1,000 으로 미래까지 달려간다
                assertThatThrownBy { clock(autoStart = false).pause() }.isInstanceOf(IllegalStateException::class.java)
                verify(exactly = 0) { gameClockChangeService.record(any(), any(), any(), any()) }
            }

            @Test
            fun `이미 멈춰 있으면 또 멈추지 못한다`() {
                // given
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.PAUSE, real(10, 0), game(6, 0), 1)

                // when & then
                assertThatThrownBy { clock(autoStart = false).pause() }.isInstanceOf(IllegalStateException::class.java)
            }

            @Test
            fun `멈춰 있지 않으면 다시 가지 못한다`() {
                // given
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.START, real(10, 0), game(6, 0), 1)

                // when & then
                assertThatThrownBy { clock(autoStart = false).resume() }.isInstanceOf(IllegalStateException::class.java)
            }
        }
    }

    @Nested
    @DisplayName("settleCatchUp - 따라잡는 시계가 실제 시각에 닿았으면 배속 1 로 적는다")
    inner class SettleCatchUp {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `닿았으면 닿은 순간을 기준으로 배속 1 을 적고 게임 시각은 그대로다`() {
                // given: CLK-02-2. 15:08:28.109 에 닿는다. 깨운 것은 15:08:29 다
                val catchUp = GameClockChange(1, ClockChangeType.CATCH_UP, real(10, 0), LocalDateTime.of(2026, 5, 3, 10, 0), 1_000)
                val meetsAt = real(15, 8).plusSeconds(28).plusNanos(109_000_000)
                every { gameClockChangeService.findLatest() } returns catchUp
                every { gameClockChangeService.record(ClockChangeType.SPEED, meetsAt, meetsAt, 1) } returns
                    GameClockChange(2, ClockChangeType.SPEED, meetsAt, meetsAt, 1)
                val clock = clock(autoStart = false)
                realClock.moveTo(real(15, 8).plusSeconds(29))
                val before = clock.now()

                // when
                val settled = clock.settleCatchUp()

                // then
                assertThat(settled).isTrue()
                assertThat(clock.now()).isEqualTo(before).isEqualTo(real(15, 8).plusSeconds(29))
            }

            @Test
            fun `아직 닿지 않았으면 적지 않는다`() {
                // given
                every { gameClockChangeService.findLatest() } returns
                    GameClockChange(1, ClockChangeType.CATCH_UP, real(10, 0), LocalDateTime.of(2026, 5, 3, 10, 0), 1_000)
                realClock.moveTo(real(15, 0))

                // when
                val settled = clock(autoStart = false).settleCatchUp()

                // then
                assertThat(settled).isFalse()
                verify(exactly = 0) { gameClockChangeService.record(any(), any(), any(), any()) }
            }
        }
    }

    private fun clock(autoStart: Boolean) =
        GameClock(gameClockChangeService, realClock, autoStart, speed = 288, catchUpMonths = 7, catchUpSpeed = 1_000)

    companion object {
        private fun real(
            hour: Int,
            minute: Int,
        ): LocalDateTime = LocalDateTime.of(2026, 12, 3, hour, minute)

        private fun game(
            hour: Int,
            minute: Int,
        ): LocalDateTime = LocalDateTime.of(2026, 7, 1, hour, minute)
    }
}
