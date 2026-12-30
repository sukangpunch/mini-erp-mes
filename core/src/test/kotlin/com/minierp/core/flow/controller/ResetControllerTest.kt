package com.minierp.core.flow.controller

import com.minierp.core.flow.facade.ResetFacade
import com.minierp.core.flow.facade.ScheduledJobFacade
import com.minierp.core.flow.fixture.ResetFixtureMapper
import com.minierp.core.flow.service.ResetService
import com.minierp.core.flow.support.PendingConfirmation
import com.minierp.core.foundation.support.MovableClock
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.fixture.GameClockFixture
import com.minierp.core.gameclock.service.GameClockChangeService
import com.minierp.core.gameclock.support.GameClock
import com.minierp.core.global.exception.GlobalExceptionHandler
import com.minierp.core.mes.collector.infrastructure.CollectorBacklog
import com.minierp.core.mes.production.fixture.ProductionFixture
import com.minierp.core.mes.production.fixture.WorkOrderSeed
import org.assertj.core.api.Assertions.assertThat
import com.minierp.core.master.fixture.MasterFixture
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.test.web.servlet.assertj.MockMvcTester
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import java.time.Duration
import java.time.LocalDateTime

/**
 * 시험 서버를 처음 상태로 되돌리는 API를 실제 Oracle 에서 확인한다(RST-01 ~ RST-07). 응답과 DB에 남은 것을 함께 본다.
 * 시계의 줄이 따로 커밋되므로 롤백으로 감싸지 않고 실제로 커밋한 뒤, 끝나면 넣은 것과 시계를 지운다.
 * 게임 시계는 마지막 줄을 메모리에 쥐므로 테스트마다 정한 시작 시각을 가진 시계와 컨트롤러를 새로 만들어 MockMvc 에 끼운다.
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
class ResetControllerTest {

    @Autowired
    lateinit var scheduledJobFacade: ScheduledJobFacade

    @Autowired
    lateinit var resetService: ResetService

    @Autowired
    lateinit var gameClockChangeService: GameClockChangeService

    @Autowired
    lateinit var collectorBacklog: CollectorBacklog

    @Autowired
    lateinit var applicationEventPublisher: ApplicationEventPublisher

    @Autowired
    lateinit var gameClockFixture: GameClockFixture

    @Autowired
    lateinit var workOrderSeed: WorkOrderSeed

    @Autowired
    lateinit var productionFixture: ProductionFixture

    @Autowired
    lateinit var resetFixtureMapper: ResetFixtureMapper

    @Autowired
    lateinit var masterFixture: MasterFixture

    private val realClock = MovableClock(REAL_START)

    private val pendingConfirmation = PendingConfirmation()

    private val gameClock by lazy {
        GameClock(gameClockChangeService, realClock, autoStart = true, speed = 60, catchUpMonths = 0, catchUpSpeed = 1_000, startPaused = true, START_AT)
    }

    @BeforeEach
    fun clearBefore() {
        gameClockFixture.시계를_지운다()
    }

    @AfterEach
    fun clearAfter() {
        gameClockFixture.시계를_지운다()
        masterFixture.계획과_기준정보를_지운다()
    }

    @Nested
    @DisplayName("GET /api/game-clock/reset -이 환경에서 초기화를 쓸 수 있는지 본다")
    inner class Get {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `켠 환경이면 쓸 수 있다고 답하고 끈 환경이면 쓸 수 없다고 답한다`() {
                // given: RST-07. 웹은 이 답으로 버튼을 보일지 정한다

                // when
                val enabled = mvc(enabled = true).get().uri(PATH).exchange()
                val disabled = mvc(enabled = false).get().uri(PATH).exchange()

                // then
                assertThat(enabled).hasStatus(HttpStatus.OK)
                assertThat(enabled).bodyJson().extractingPath("$.enabled").isEqualTo(true)
                assertThat(disabled).hasStatus(HttpStatus.OK)
                assertThat(disabled).bodyJson().extractingPath("$.enabled").isEqualTo(false)
            }
        }
    }

    @Nested
    @DisplayName("POST /api/game-clock/reset -거래와 시계를 비우고 처음 시각으로 되돌린다")
    inner class Reset {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `흐르던 공장을 비우고 기준정보는 남기며 시계는 12-01 04_00 에 멈춰 있다`() {
                // given: RST-01-1. 수주, 작업지시, 사이클이 쌓였고 시계가 흐른다
                val (first, _) = workOrderSeed.사출_작업지시_둘()
                productionFixture.사이클(first, count = 3, from = LocalDateTime.of(2026, 11, 24, 6, 0))
                val mvc = mvc(enabled = true)
                gameClock.start()
                realClock.moveTo(REAL_START.plusMinutes(10))

                // when
                val result = mvc.post().uri(PATH).exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.OK)
                assertThat(result).bodyJson().extractingPath("$.gameTime").isEqualTo("2026-12-01T04:00:00")
                assertThat(result).bodyJson().extractingPath("$.paused").isEqualTo(true)
                assertThat(listOf("sales_order", "production_order", "work_order", "cycle_log", "scheduled_job_run"))
                    .allSatisfy { assertThat(resetFixtureMapper.count(it)).isZero() }
                assertThat(listOf("item", "equipment", "mold", "work_calendar", "customer"))
                    .allSatisfy { assertThat(resetFixtureMapper.count(it)).isPositive() }
                // 흐르던 시계를 멈춘 줄까지 지우고 새로 시작한 멈춘 줄 하나만 남는다
                assertThat(gameClockFixture.시계의_종류들()).containsExactly(ClockChangeType.PAUSE)
            }

            @Test
            fun `확인 카드가 떠 있어도 받고 카드가 사라진다`() {
                // given: RST-06-2. 05:00 계획 카드가 떠 있다
                gameClockFixture.확인을_기다리는_일(JobType.PLAN, LocalDateTime.of(2026, 12, 2, 5, 0))
                val mvc = mvc(enabled = true)

                // when
                val result = mvc.post().uri(PATH).exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.OK)
                assertThat(gameClockFixture.경계의_일들()).isEmpty()
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `끈 환경이면 404 로 거절하고 아무것도 지우지 않는다`() {
                // given: RST-01-2. 수주가 있다
                workOrderSeed.사출_작업지시_둘()

                // when
                val result = mvc(enabled = false).post().uri(PATH).exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.NOT_FOUND)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("RESET_DISABLED")
                assertThat(resetFixtureMapper.count("sales_order")).isEqualTo(1)
            }

            @Test
            fun `경계의 일이 도는 동안이면 409 로 거절하고 아무것도 지우지 않는다`() {
                // given: RST-06-1. 05:00 에 시계를 멈추고 기록을 기다리는 중이다
                workOrderSeed.사출_작업지시_둘()
                val mvc = mvc(enabled = true)
                gameClock.beginBoundary()

                // when
                val result = mvc.post().uri(PATH).exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.CONFLICT)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("GAME_CLOCK_BOUNDARY_RUNNING")
                assertThat(resetFixtureMapper.count("sales_order")).isEqualTo(1)
            }
        }
    }

    private fun mvc(enabled: Boolean): MockMvcTester {
        val resetFacade = ResetFacade(
            scheduledJobFacade,
            resetService,
            gameClock,
            collectorBacklog,
            pendingConfirmation,
            applicationEventPublisher,
            enabled,
            BOUNDARY_WAIT,
            Duration.ZERO,
        )
        return MockMvcTester.create(
            MockMvcBuilders.standaloneSetup(ResetController(resetFacade)).setControllerAdvice(GlobalExceptionHandler()).build(),
        )
    }

    companion object {
        private const val PATH = "/api/game-clock/reset"
        private val REAL_START: LocalDateTime = LocalDateTime.of(2026, 12, 9, 10, 0)
        private val START_AT: LocalDateTime = LocalDateTime.of(2026, 12, 1, 4, 0)
        private val BOUNDARY_WAIT: Duration = Duration.ofSeconds(1)
    }
}
