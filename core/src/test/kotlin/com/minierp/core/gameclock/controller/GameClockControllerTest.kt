package com.minierp.core.gameclock.controller

import com.minierp.core.foundation.support.MovableClock
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.fixture.GameClockFixture
import com.minierp.core.gameclock.service.GameClockChangeService
import com.minierp.core.gameclock.service.ScheduledJobRunService
import com.minierp.core.gameclock.support.GameClock
import com.minierp.core.global.exception.GlobalExceptionHandler
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.test.web.servlet.assertj.MockMvcTester
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import java.time.LocalDateTime

/**
 * 공장을 켜고 멈추는 API를 실제 Oracle에서 확인한다(CLK-09). 응답과 시계에 남은 줄을 함께 본다.
 * 게임 시계는 마지막 줄을 메모리에 쥐므로, 테스트마다 서버처럼 멈춘 채 시작하는 시계와 컨트롤러를 새로 만들어 MockMvc 에 끼운다.
 * 컨텍스트를 테스트마다 다시 띄우면 함께 쓰는 Oracle 컨테이너가 멈춘다. 서비스와 DB는 컨텍스트의 것을 그대로 쓴다.
 * 시계의 줄은 따로 커밋되므로 테스트의 앞뒤에서 지운다.
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
class GameClockControllerTest {

    @Autowired
    lateinit var gameClockChangeService: GameClockChangeService

    @Autowired
    lateinit var gameClockFixture: GameClockFixture

    @Autowired
    lateinit var scheduledJobRunService: ScheduledJobRunService

    private val realClock = MovableClock(REAL_START)

    private lateinit var mvc: MockMvcTester

    private lateinit var gameClock: GameClock

    @BeforeEach
    fun setUp() {
        gameClockFixture.시계를_지운다()
        gameClock = GameClock(
            gameClockChangeService,
            realClock,
            autoStart = true,
            speed = 288,
            catchUpMonths = 0,
            catchUpSpeed = 1_000,
            startPaused = true,
        )
        mvc = MockMvcTester.create(
            MockMvcBuilders.standaloneSetup(GameClockController(scheduledJobRunService, gameClock)).setControllerAdvice(GlobalExceptionHandler()).build(),
        )
    }

    @AfterEach
    fun clearAfter() {
        gameClockFixture.시계를_지운다()
    }

    @Nested
    @DisplayName("GET /api/game-clock - 지금 시계를 본다")
    inner class Get {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `처음 켜면 켤 때의 시각에서 멈춘 채로 기다린다`() {
                // given: CLK-09-1. 저장한 시계가 없다. 실제 12-05 10:00 에 처음 물으면 시계가 시작한다
                mvc.get().uri(PATH).exchange()

                // when: 10:05 에 본다
                realClock.moveTo(REAL_START.plusMinutes(5))
                val result = mvc.get().uri(PATH).exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.OK)
                assertThat(result).bodyJson().extractingPath("$.gameTime").isEqualTo("2026-12-05T10:00:00")
                assertThat(result).bodyJson().extractingPath("$.paused").isEqualTo(true)
                assertThat(result).bodyJson().extractingPath("$.speed").isEqualTo(288)
                // 멈춘 줄 하나로 시작한다. 두 줄로 나눠 적으면 그 사이에 죽었을 때 흐르는 시계로 다시 뜬다
                assertThat(gameClockFixture.시계의_종류들()).containsExactly(ClockChangeType.PAUSE)
            }
        }
    }

    @Nested
    @DisplayName("POST /api/game-clock/start - 공장을 켠다")
    inner class Start {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `켜면 켠 순간부터 배속 288로 흐른다`() {
                // given: CLK-09-2. 10:00 에 멈춘 채 시작했다
                mvc.get().uri(PATH).exchange()

                // when: 10:10 에 켜고 10:15 에 본다
                realClock.moveTo(REAL_START.plusMinutes(10))
                val started = mvc.post().uri("$PATH/start").exchange()
                realClock.moveTo(REAL_START.plusMinutes(15))
                val result = mvc.get().uri(PATH).exchange()

                // then: 멈춰 있던 10분은 흐르지 않았다
                assertThat(started).hasStatus(HttpStatus.OK)
                assertThat(started).bodyJson().extractingPath("$.paused").isEqualTo(false)
                assertThat(result).bodyJson().extractingPath("$.gameTime").isEqualTo("2026-12-06T10:00:00")
                assertThat(gameClockFixture.시계의_종류들())
                    .containsExactly(ClockChangeType.PAUSE, ClockChangeType.RESUME)
            }

            @Test
            fun `흐르는 것을 켜면 시계를 바꾸지 않고 지금 상태를 돌려준다`() {
                // given: CLK-09-4. 10:10 에 켰다
                mvc.get().uri(PATH).exchange()
                realClock.moveTo(REAL_START.plusMinutes(10))
                mvc.post().uri("$PATH/start").exchange()

                // when: 또 켠다
                val result = mvc.post().uri("$PATH/start").exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.OK)
                assertThat(result).bodyJson().extractingPath("$.paused").isEqualTo(false)
                assertThat(gameClockFixture.시계의_종류들())
                    .containsExactly(ClockChangeType.PAUSE, ClockChangeType.RESUME)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `확인을 기다리는 동안 켜면 409 와 기다리는 중이라는 오류를 돌려주고 시계는 멈춘 채다 (CNF-03-2)`() {
                // given: 05:00 계획 카드가 떠 있다. 시계는 멈춘 채 시작한다
                mvc.get().uri(PATH).exchange()
                gameClockFixture.확인을_기다리는_일(JobType.PLAN, REAL_START.minusHours(5))

                // when
                val result = mvc.post().uri("$PATH/start").exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.CONFLICT)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("GAME_CLOCK_CONFIRMATION_WAITING")
                assertThat(gameClockFixture.시계의_종류들()).containsExactly(ClockChangeType.PAUSE)
            }

            @Test
            fun `경계의 일이 도는 동안 켜면 409 와 도는 중이라는 오류를 돌려주고 시계는 멈춘 채다 (CNF-03-3)`() {
                // given: 경비원이 시계를 멈추고 기록을 기다리고 있다. 카드는 아직 없다
                mvc.get().uri(PATH).exchange()
                gameClock.beginBoundary()

                // when
                val result = mvc.post().uri("$PATH/start").exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.CONFLICT)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("GAME_CLOCK_BOUNDARY_RUNNING")
                assertThat(gameClockFixture.시계의_종류들()).containsExactly(ClockChangeType.PAUSE)
            }
        }
    }

    @Nested
    @DisplayName("POST /api/game-clock/stop - 공장을 멈춘다")
    inner class Stop {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `멈추면 그 시각에 머문다`() {
                // given: CLK-09-3. 10:10 에 켰다
                mvc.get().uri(PATH).exchange()
                realClock.moveTo(REAL_START.plusMinutes(10))
                mvc.post().uri("$PATH/start").exchange()

                // when: 10:15 에 멈추고 10:30 에 본다
                realClock.moveTo(REAL_START.plusMinutes(15))
                val stopped = mvc.post().uri("$PATH/stop").exchange()
                realClock.moveTo(REAL_START.plusMinutes(30))
                val result = mvc.get().uri(PATH).exchange()

                // then
                assertThat(stopped).hasStatus(HttpStatus.OK)
                assertThat(result).bodyJson().extractingPath("$.gameTime").isEqualTo("2026-12-06T10:00:00")
                assertThat(result).bodyJson().extractingPath("$.paused").isEqualTo(true)
            }

            @Test
            fun `이미 멈춘 것을 멈추면 시계를 바꾸지 않고 지금 상태를 돌려준다`() {
                // given: CLK-09-4. 멈춘 채 시작했다
                mvc.get().uri(PATH).exchange()

                // when
                val result = mvc.post().uri("$PATH/stop").exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.OK)
                assertThat(result).bodyJson().extractingPath("$.paused").isEqualTo(true)
                assertThat(gameClockFixture.시계의_종류들()).containsExactly(ClockChangeType.PAUSE)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `따라잡는 동안 멈추면 422 와 따라잡는 중이라는 오류를 돌려준다`() {
                // given: CLK-09-5. 정상 시각 버전처럼 7개월 전에서 따라잡는 중이다
                // 이 클래스는 트랜잭션으로 감싸지 않아 곧바로 커밋된다
                gameClockFixture.시계(ClockChangeType.CATCH_UP, REAL_START, REAL_START.minusMonths(7), 1_000)

                // when
                val result = mvc.post().uri("$PATH/stop").exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.UNPROCESSABLE_ENTITY)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("GAME_CLOCK_CATCHING_UP")
                assertThat(gameClockFixture.시계의_종류들()).containsExactly(ClockChangeType.CATCH_UP)
            }

            @Test
            fun `경계의 일이 도는 동안 멈추면 409 를 돌려준다 (CNF-03-3)`() {
                // given: 멈춰도 일이 끝나면 경비원이 다시 켜므로, 멈추기를 받은 것처럼 보이면 사람을 속인다
                mvc.get().uri(PATH).exchange()
                gameClock.beginBoundary()

                // when
                val result = mvc.post().uri("$PATH/stop").exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.CONFLICT)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("GAME_CLOCK_BOUNDARY_RUNNING")
            }
        }
    }

    companion object {
        private const val PATH = "/api/game-clock"
        private val REAL_START: LocalDateTime = LocalDateTime.of(2026, 12, 5, 10, 0)
    }
}
