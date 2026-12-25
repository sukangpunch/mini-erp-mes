package com.minierp.core.gameclock.support

import com.minierp.core.foundation.support.MovableClock
import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.domain.GameClockChange
import com.minierp.core.gameclock.exception.GameClockErrorCode.BOUNDARY_RUNNING
import com.minierp.core.gameclock.exception.GameClockErrorCode.CLOCK_CATCHING_UP
import com.minierp.core.gameclock.exception.GameClockErrorCode.CONFIRMATION_WAITING
import com.minierp.core.gameclock.service.GameClockChangeService
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.exception.ErrorCode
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
                val clock = clock(autoStart = true, catchUpMonths = 0)
                val first = clock.now()
                realClock.moveTo(real(10, 5))

                // then
                assertThat(first).isEqualTo(real(10, 0))
                assertThat(clock.now()).isEqualTo(real(10, 0).plusDays(1))
            }

            @Test
            fun `멈춘 채 시작하게 했으면 켤 때의 시각에서 멈춘 채로 기다린다`() {
                // given: CLK-09-1. 실제 12-03 10:00 에 처음 켠다
                every { gameClockChangeService.findLatest() } returns null
                every { gameClockChangeService.record(ClockChangeType.PAUSE, real(10, 0), real(10, 0), 288) } returns
                    GameClockChange(1, ClockChangeType.PAUSE, real(10, 0), real(10, 0), 288)

                // when: 10:05 에 본다
                val clock = clock(autoStart = true, catchUpMonths = 0, startPaused = true)
                clock.now()
                realClock.moveTo(real(10, 5))

                // then: 멈춘 줄 하나만 적는다. 두 줄로 나눠 적으면 그 사이에 죽었을 때 흐르는 시계로 다시 뜬다
                assertThat(clock.status().gameTime).isEqualTo(real(10, 0))
                assertThat(clock.status().paused).isTrue()
                verify(exactly = 0) { gameClockChangeService.record(ClockChangeType.START, any(), any(), any()) }
            }

            @Test
            fun `시작 시각을 정했으면 켤 때의 실제 시각과 상관없이 그 게임 시각에서 멈춘 채 시작한다`() {
                // given: RST-03-2. 실제 12-03 10:00 에 배포했다. 시작 시각은 게임 12-01 04:00 이다
                every { gameClockChangeService.findLatest() } returns null
                every { gameClockChangeService.record(ClockChangeType.PAUSE, real(10, 0), START_AT, 288) } returns
                    GameClockChange(1, ClockChangeType.PAUSE, real(10, 0), START_AT, 288)

                // when
                val clock = clock(autoStart = true, catchUpMonths = 0, startPaused = true, startAt = START_AT)
                clock.now()
                realClock.moveTo(real(10, 5))

                // then
                assertThat(clock.status().gameTime).isEqualTo(START_AT)
                assertThat(clock.status().paused).isTrue()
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

            @Test
            fun `과거에서 따라잡게 하면서 멈춘 채 시작하게 하면 만들지 않는다`() {
                // given: 따라잡는 동안에는 멈출 수 없다(CLK-02-3)

                // when & then
                assertThatThrownBy { clock(autoStart = true, catchUpMonths = 7, startPaused = true) }
                    .isInstanceOf(IllegalArgumentException::class.java)
            }
        }
    }

    @Nested
    @DisplayName("start, stop - 사람이 공장을 켜고 멈춘다")
    inner class StartAndStop {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `켜면 켠 순간부터 흐르고 멈추면 그 시각에 머문다`() {
                // given: CLK-09-2, CLK-09-3. 실제 10:00 에 게임 06:00 에서 멈춰 있다. 배속 1
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.PAUSE, real(10, 0), game(6, 0), 1)
                every { gameClockChangeService.record(ClockChangeType.RESUME, real(10, 10), game(6, 0), 1) } returns
                    GameClockChange(2, ClockChangeType.RESUME, real(10, 10), game(6, 0), 1)
                every { gameClockChangeService.record(ClockChangeType.PAUSE, real(10, 15), game(6, 5), 1) } returns
                    GameClockChange(3, ClockChangeType.PAUSE, real(10, 15), game(6, 5), 1)
                val clock = clock(autoStart = false)

                // when: 10:10 에 켜고 10:15 에 멈춘 뒤 10:30 에 본다
                realClock.moveTo(real(10, 10))
                val started = clock.start()
                realClock.moveTo(real(10, 15))
                clock.stop()
                realClock.moveTo(real(10, 30))

                // then: 멈춰 있던 10분은 흐르지 않았다
                assertThat(started.paused).isFalse()
                assertThat(clock.status().gameTime).isEqualTo(game(6, 5))
                assertThat(clock.status().paused).isTrue()
            }

            @Test
            fun `이미 멈춘 것을 멈추면 시계를 바꾸지 않고 지금 상태를 돌려준다`() {
                // given: CLK-09-4
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.PAUSE, real(10, 0), game(6, 0), 1)
                realClock.moveTo(real(10, 20))

                // when
                val status = clock(autoStart = false).stop()

                // then
                assertThat(status.paused).isTrue()
                assertThat(status.gameTime).isEqualTo(game(6, 0))
                verify(exactly = 0) { gameClockChangeService.record(any(), any(), any(), any()) }
            }

            @Test
            fun `따라잡기가 실제 시각에 닿았으면 배속 1 을 적고 멈춘다`() {
                // given: 7개월 전에서 배속 1,000 으로 따라잡아 실제 시각에 닿았는데 경비원이 아직 적지 않았다
                every { gameClockChangeService.findLatest() } returns
                    GameClockChange(1, ClockChangeType.CATCH_UP, real(10, 0), real(10, 0).minusMinutes(999), 1_000)
                every { gameClockChangeService.record(ClockChangeType.SPEED, any(), any(), 1) } answers {
                    GameClockChange(2, ClockChangeType.SPEED, secondArg(), thirdArg(), 1)
                }
                every { gameClockChangeService.record(ClockChangeType.PAUSE, real(10, 5), real(10, 5), 1) } returns
                    GameClockChange(3, ClockChangeType.PAUSE, real(10, 5), real(10, 5), 1)
                realClock.moveTo(real(10, 5))

                // when
                val status = clock(autoStart = false).stop()

                // then
                assertThat(status.paused).isTrue()
                assertThat(status.gameTime).isEqualTo(real(10, 5))
            }

            @Test
            fun `흐르는 것을 켜면 시계를 바꾸지 않고 지금 상태를 돌려준다`() {
                // given: CLK-09-4
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.START, real(10, 0), game(6, 0), 1)
                realClock.moveTo(real(10, 20))

                // when
                val status = clock(autoStart = false).start()

                // then
                assertThat(status.paused).isFalse()
                assertThat(status.gameTime).isEqualTo(game(6, 20))
                verify(exactly = 0) { gameClockChangeService.record(any(), any(), any(), any()) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `따라잡는 동안 멈추면 따라잡는 중이라는 오류를 낸다`() {
                // given: CLK-09-5
                every { gameClockChangeService.findLatest() } returns
                    GameClockChange(1, ClockChangeType.CATCH_UP, real(10, 0), LocalDateTime.of(2026, 5, 3, 10, 0), 1_000)

                // when & then
                assertThatThrownBy { clock(autoStart = false).stop() }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(CLOCK_CATCHING_UP)
                    }
                verify(exactly = 0) { gameClockChangeService.record(any(), any(), any(), any()) }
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

    @Nested
    @DisplayName("pauseIfRunning - 경계에서 기록을 기다리려고 흐르는 시계만 멈춘다")
    inner class PauseIfRunning {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `흐르고 있으면 그 시각에 멈추고 멈췄다고 돌려준다`() {
                // given: CNF-06. 실제 10:00 = 게임 06:00, 배속 1 로 흐른다
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.START, real(10, 0), game(6, 0), 1)
                every { gameClockChangeService.record(ClockChangeType.PAUSE, real(10, 1), game(6, 1), 1) } returns
                    GameClockChange(2, ClockChangeType.PAUSE, real(10, 1), game(6, 1), 1)
                realClock.moveTo(real(10, 1))
                val clock = clock(autoStart = false)

                // when
                val paused = clock.pauseIfRunning()

                // then
                assertThat(paused).isTrue()
                assertThat(clock.status().paused).isTrue()
            }

            @Test
            fun `사람이 멈춰 두었으면 바꾸지 않고 멈추지 않았다고 돌려준다`() {
                // given: 멈춘 채 다시 켠 core 가 밀린 경계를 돈다. 다시 켜는 것은 사람의 몫이다
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.PAUSE, real(10, 0), game(6, 0), 1)

                // when & then
                assertThat(clock(autoStart = false).pauseIfRunning()).isFalse()
                verify(exactly = 0) { gameClockChangeService.record(any(), any(), any(), any()) }
            }

            @Test
            fun `따라잡는 동안에는 멈추지 않고 멈추지 않았다고 돌려준다`() {
                // given: CLK-02-3. 따라잡는 동안 멈추면 다시 간 줄이 실제 시각을 넘을 수 있다
                every { gameClockChangeService.findLatest() } returns
                    GameClockChange(1, ClockChangeType.CATCH_UP, real(10, 0), real(10, 0).minusMonths(7), 1_000)

                // when & then
                assertThat(clock(autoStart = false).pauseIfRunning()).isFalse()
                verify(exactly = 0) { gameClockChangeService.record(any(), any(), any(), any()) }
            }
        }
    }

    @Nested
    @DisplayName("restart - 비운 뒤 시계를 처음 시각으로 되돌린다")
    inner class Restart {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `흐르던 시계도 정한 게임 시각에서 멈춘 줄로 다시 시작한다`() {
                // given: RST-03-1. 게임 12-03 14:20 에 흐르던 시계를 비웠다. 실제 10:20 이다
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.RESUME, real(10, 0), game(6, 0), 288)
                every { gameClockChangeService.record(ClockChangeType.PAUSE, real(10, 20), START_AT, 288) } returns
                    GameClockChange(9, ClockChangeType.PAUSE, real(10, 20), START_AT, 288)
                val clock = clock(autoStart = true, catchUpMonths = 0, startPaused = true, startAt = START_AT)
                clock.now()
                realClock.moveTo(real(10, 20))

                // when
                val status = clock.restart()
                realClock.moveTo(real(10, 30))

                // then: 옛 줄을 읽지 않고 새 줄로 센다
                assertThat(status.gameTime).isEqualTo(START_AT)
                assertThat(clock.status().gameTime).isEqualTo(START_AT)
                assertThat(clock.status().paused).isTrue()
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `시작 시각이 없거나 따라잡는 시계면 되돌릴 수 없다고 답한다`() {
                // given: 정상 시각 버전처럼 시작 시각이 없거나 과거에서 따라잡는다

                // when & then
                assertThat(clock(autoStart = true, catchUpMonths = 0, startPaused = true, startAt = START_AT).canRestart()).isTrue()
                assertThat(clock(autoStart = true, catchUpMonths = 0, startPaused = true).canRestart()).isFalse()
                assertThat(clock(autoStart = true, catchUpMonths = 7, startAt = START_AT).canRestart()).isFalse()
            }

            @Test
            fun `시작 시각을 정하지 않았으면 다시 시작하지 않는다`() {
                // given: 정상 시각 버전처럼 시작 시각이 없다
                val clock = clock(autoStart = true, catchUpMonths = 0, startPaused = true)

                // when & then
                assertThatThrownBy { clock.restart() }.isInstanceOf(IllegalStateException::class.java)
                verify(exactly = 0) { gameClockChangeService.record(any(), any(), any(), any()) }
            }
        }
    }

    @Nested
    @DisplayName("beginBoundary - 경계의 일이 도는 동안 사람이 시계를 켜고 멈추지 못하게 한다")
    inner class BeginBoundary {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `경계의 일이 끝나면 다시 켜고 멈출 수 있다`() {
                // given: 사람이 멈춰 둔 시계다
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.PAUSE, real(10, 0), game(6, 0), 1)
                every { gameClockChangeService.record(ClockChangeType.RESUME, real(10, 0), game(6, 0), 1) } returns
                    GameClockChange(2, ClockChangeType.RESUME, real(10, 0), game(6, 0), 1)
                val clock = clock(autoStart = false)
                clock.beginBoundary()

                // when
                clock.endBoundary()

                // then
                assertThat(clock.isAtBoundary()).isFalse()
                assertThat(clock.start().paused).isFalse()
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `도는 동안 켜거나 멈추면 409 로 거절하고 시계를 바꾸지 않는다`() {
                // given: CNF-03-3. 경비원이 시계를 멈추고 기록을 기다리고 있다
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.PAUSE, real(10, 0), game(6, 0), 1)
                val clock = clock(autoStart = false)

                // when
                clock.beginBoundary()

                // then
                assertThat(clock.isAtBoundary()).isTrue()
                assertThatThrownBy { clock.start() }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode").isEqualTo(BOUNDARY_RUNNING)
                assertThatThrownBy { clock.stop() }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode").isEqualTo(BOUNDARY_RUNNING)
                verify(exactly = 0) { gameClockChangeService.record(any(), any(), any(), any()) }
            }
        }
    }

    @Nested
    @DisplayName("hold, resumeIfFree, startWhenFree - 붙잡는 손(변경안)이 시계를 멈추고 풀리면 다시 켠다")
    inner class Hold {

        // 붙잡는 손 하나. 값이 있으면 붙잡고 있고 그 값이 사람이 켤 때 받는 오류다
        private var holding: ErrorCode? = null
        private val hold = ClockHold { holding?.let { BusinessException(it, listOf("7")) } }

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `흐르던 시계는 붙잡을 때 멈추고 손이 풀린 뒤 다시 켠다`() {
                // given: APV-10-1. 실제 10:00 = 게임 06:00, 배속 1 로 흐른다
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.START, real(10, 0), game(6, 0), 1)
                recordsAnything()
                val clock = clock(autoStart = false, holds = listOf(hold))

                // when: 10:10 에 붙잡고, 10:20 에 손이 풀린다
                realClock.moveTo(real(10, 10))
                clock.hold()
                holding = WAITING
                realClock.moveTo(real(10, 20))
                val stillHeld = clock.status()
                holding = null
                clock.resumeIfFree()
                realClock.moveTo(real(10, 30))

                // then: 붙잡힌 10분은 흐르지 않았다
                assertThat(stillHeld.paused).isTrue()
                assertThat(stillHeld.gameTime).isEqualTo(game(6, 10))
                assertThat(clock.status().paused).isFalse()
                assertThat(clock.status().gameTime).isEqualTo(game(6, 20))
            }

            @Test
            fun `붙잡힌 동안 확인하면 멈춘 채 두고 손이 풀리면 그때 켠다`() {
                // given: APV-10-3. 카드를 기다리며 멈춘 시계를 변경안이 붙잡았다
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.PAUSE, real(10, 0), game(5, 0), 1)
                recordsAnything()
                val clock = clock(autoStart = false, holds = listOf(hold))
                clock.hold()
                holding = WAITING

                // when: 카드를 확인한 뒤 손이 풀린다
                val confirmed = clock.startWhenFree()
                holding = null
                clock.resumeIfFree()

                // then
                assertThat(confirmed.paused).isTrue()
                assertThat(clock.status().paused).isFalse()
            }

            @Test
            fun `사람이 멈춰 둔 시계는 손이 풀려도 멈춘 채 둔다`() {
                // given: APV-10-4. 사람이 멈춘 뒤에 변경안이 붙잡았다
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.PAUSE, real(10, 0), game(6, 0), 1)
                val clock = clock(autoStart = false, holds = listOf(hold))
                clock.hold()
                holding = WAITING

                // when
                holding = null
                clock.resumeIfFree()

                // then
                assertThat(clock.status().paused).isTrue()
                verify(exactly = 0) { gameClockChangeService.record(any(), any(), any(), any()) }
            }

            @Test
            fun `붙잡힌 동안 사람이 멈추면 손이 풀려도 멈춘 채 둔다`() {
                // given: APV-10. 흐르던 시계를 변경안이 붙잡았다
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.START, real(10, 0), game(6, 0), 1)
                recordsAnything()
                val clock = clock(autoStart = false, holds = listOf(hold))
                clock.hold()
                holding = WAITING

                // when: 사람이 멈춘 뒤 손이 풀린다
                clock.stop()
                holding = null
                clock.resumeIfFree()

                // then
                assertThat(clock.status().paused).isTrue()
            }

            @Test
            fun `경계의 일이 도는 동안에는 손이 풀려도 켜지 않는다`() {
                // given: 흐르던 시계를 변경안이 붙잡았고, 경계의 일이 돈다
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.START, real(10, 0), game(6, 0), 1)
                recordsAnything()
                val clock = clock(autoStart = false, holds = listOf(hold))
                clock.hold()
                clock.beginBoundary()

                // when
                clock.resumeIfFree()
                val duringBoundary = clock.status()
                clock.endBoundary()
                clock.resumeIfFree()

                // then: 경계의 일이 끝난 뒤에 켠다
                assertThat(duringBoundary.paused).isTrue()
                assertThat(clock.status().paused).isFalse()
            }

            @Test
            fun `붙잡는 손이 아직 있으면 holdIfHeld 가 흐르는 시계를 멈춘다`() {
                // given: 변경안의 커밋 뒤에 도는 신호. 커밋 전에 경계의 일이 시계를 켰다
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.START, real(10, 0), game(6, 0), 1)
                recordsAnything()
                holding = WAITING
                val clock = clock(autoStart = false, holds = listOf(hold))

                // when
                clock.holdIfHeld()

                // then
                assertThat(clock.status().paused).isTrue()
            }

            @Test
            fun `붙잡는 손이 있는지 알아보지 못하면 holdIfHeld 가 안전한 쪽으로 멈춘다`() {
                // given: 커밋 뒤에 손을 읽다 DB 오류가 났다. 멈추지 않으면 기다리는 변경안이 있어도 시계가 흐를 수 있다
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.START, real(10, 0), game(6, 0), 1)
                recordsAnything()
                val broken = ClockHold { throw IllegalStateException("DB 오류") }
                val clock = clock(autoStart = false, holds = listOf(broken))

                // when
                clock.holdIfHeld()

                // then: 붙잡는 것이 없었다면 사람이 켜면 된다
                assertThat(clock.status().paused).isTrue()
            }

            @Test
            fun `붙잡던 손이 이미 풀렸으면 holdIfHeld 가 시계를 바꾸지 않는다`() {
                // given: 등록의 신호가 늦게 오는 사이에 변경안이 거절되어 시계가 다시 흐른다
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.START, real(10, 0), game(6, 0), 1)
                val clock = clock(autoStart = false, holds = listOf(hold))

                // when
                clock.holdIfHeld()

                // then: 붙잡는 것이 없는데 멈추면 사람이 켜야만 다시 간다
                assertThat(clock.status().paused).isFalse()
                verify(exactly = 0) { gameClockChangeService.record(any(), any(), any(), any()) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `붙잡힌 동안 사람이 켜면 손의 오류로 거절하고 시계를 바꾸지 않는다`() {
                // given: APV-10-2
                every { gameClockChangeService.findLatest() } returns GameClockChange(1, ClockChangeType.PAUSE, real(10, 0), game(6, 0), 1)
                holding = WAITING
                val clock = clock(autoStart = false, holds = listOf(hold))

                // when & then
                assertThatThrownBy { clock.start() }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(WAITING)
                        assertThat(it.details).containsExactly("7")
                    }
                assertThat(clock.status().paused).isTrue()
                verify(exactly = 0) { gameClockChangeService.record(any(), any(), any(), any()) }
            }

            @Test
            fun `따라잡는 동안에는 붙잡지 못하고 따라잡는 중이라는 오류를 낸다`() {
                // given: CLK-02-3. 따라잡는 시계는 멈출 수 없다
                every { gameClockChangeService.findLatest() } returns
                    GameClockChange(1, ClockChangeType.CATCH_UP, real(10, 0), real(10, 0).minusMonths(7), 1_000)

                // when & then
                assertThatThrownBy { clock(autoStart = false).hold() }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(CLOCK_CATCHING_UP)
                    }
                verify(exactly = 0) { gameClockChangeService.record(ClockChangeType.PAUSE, any(), any(), any()) }
            }
        }
    }

    // 바꾼 줄을 그대로 저장한 것으로 돌려준다
    private fun recordsAnything() {
        every { gameClockChangeService.record(any(), any(), any(), any()) } answers {
            GameClockChange(9, firstArg(), secondArg(), thirdArg(), arg(3))
        }
    }

    private fun clock(
        autoStart: Boolean,
        catchUpMonths: Long = 7,
        startPaused: Boolean = false,
        startAt: LocalDateTime? = null,
        holds: List<ClockHold> = emptyList(),
    ) = GameClock(gameClockChangeService, realClock, autoStart, speed = 288, catchUpMonths, catchUpSpeed = 1_000, startPaused, startAt) { holds }

    companion object {
        private val START_AT: LocalDateTime = LocalDateTime.of(2026, 12, 1, 4, 0)

        // 시험용 손이 내는 오류. 변경안의 오류 코드는 change 에 있어 gameclock 의 것으로 대신한다
        private val WAITING: ErrorCode = CONFIRMATION_WAITING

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
