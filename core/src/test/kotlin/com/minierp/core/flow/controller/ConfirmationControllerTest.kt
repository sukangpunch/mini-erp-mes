package com.minierp.core.flow.controller

import com.minierp.core.flow.dto.internal.ConfirmationDetailDto
import com.minierp.core.flow.dto.internal.PlannedLineDto
import com.minierp.core.flow.dto.internal.PlanningResultDto
import com.minierp.core.flow.facade.ConfirmationFacade
import com.minierp.core.flow.support.PendingConfirmation
import com.minierp.core.foundation.support.MovableClock
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.dto.internal.DueJobDto
import com.minierp.core.gameclock.fixture.GameClockFixture
import com.minierp.core.gameclock.service.GameClockChangeService
import com.minierp.core.gameclock.service.ScheduledJobRunService
import com.minierp.core.gameclock.support.GameClock
import com.minierp.core.global.exception.GlobalExceptionHandler
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.mes.workorder.service.WorkOrderService
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.groups.Tuple.tuple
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
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 확인을 기다리는 일의 카드를 읽고 확인하는 API를 실제 Oracle에서 확인한다(CNF-01, CNF-02).
 * 게임 시계는 마지막 줄을 메모리에 쥐므로 GameClockControllerTest 처럼 테스트마다 멈춘 채 시작하는 시계로 컨트롤러를 새로 만든다.
 * 경계 일과 시계의 줄은 따로 커밋되므로 테스트의 앞뒤에서 지운다.
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
class ConfirmationControllerTest {

    @Autowired
    lateinit var scheduledJobRunService: ScheduledJobRunService

    @Autowired
    lateinit var gameClockChangeService: GameClockChangeService

    @Autowired
    lateinit var workOrderService: WorkOrderService

    @Autowired
    lateinit var equipmentService: EquipmentService

    @Autowired
    lateinit var applicationEventPublisher: ApplicationEventPublisher

    @Autowired
    lateinit var gameClockFixture: GameClockFixture

    private lateinit var mvc: MockMvcTester

    private val pendingConfirmation = PendingConfirmation()

    @BeforeEach
    fun `멈춘 채 시작하는 시계로 컨트롤러를 만든다`() {
        gameClockFixture.시계를_지운다()
        val gameClock = GameClock(
            gameClockChangeService,
            MovableClock(REAL_START),
            autoStart = true,
            speed = 60,
            catchUpMonths = 0,
            catchUpSpeed = 1_000,
            startPaused = true,
        )
        val facade = ConfirmationFacade(scheduledJobRunService, workOrderService, equipmentService, gameClock, pendingConfirmation, applicationEventPublisher)
        mvc = MockMvcTester.create(
            MockMvcBuilders.standaloneSetup(ConfirmationController(facade)).setControllerAdvice(GlobalExceptionHandler()).build(),
        )
        gameClock.status()
    }

    @AfterEach
    fun `넣은 것을 지운다`() {
        gameClockFixture.시계를_지운다()
    }

    @Nested
    @DisplayName("GET /api/game-clock/confirmation - 확인을 기다리는 일의 카드를 읽는다")
    inner class Get {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `기다리는 일이 있으면 그 일과 남긴 말을 돌려준다 (CNF-02-2)`() {
                // given: 05:00 계획 카드가 떠 있다. 이 core 는 쥐고 있던 자세한 것이 없다(다시 켠 것과 같다)
                gameClockFixture.확인을_기다리는_일(JobType.PLAN, DUE_AT)

                // when
                val result = mvc.get().uri(PATH).exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.OK)
                assertThat(result).bodyJson().extractingPath("$.jobType").isEqualTo("PLAN")
                assertThat(result).bodyJson().extractingPath("$.dueAt").isEqualTo("2026-12-10T05:00:00")
                assertThat(result).bodyJson().extractingPath("$.message").isEqualTo("계획 1줄, 건너뜀 0줄")
                assertThat(result).bodyJson().extractingPath("$.workOrders").asArray().isEmpty()
            }

            @Test
            fun `계획한 줄마다 품목, 주문, 예약, 생산 수량과 준비되는 날, 늦는 날수를 담는다 (CNF-01-1)`() {
                // given: 300개 가운데 100개를 재고에서 잡고 200개를 만들며, 납기보다 하루 늦게 준비된다
                gameClockFixture.확인을_기다리는_일(JobType.PLAN, DUE_AT)
                val planned = PlannedLineDto("SO-1", 1, "F-LH", 300, 100, 200, LocalDate.of(2026, 12, 13), 1)
                pendingConfirmation.hold(ConfirmationDetailDto(DueJobDto(JobType.PLAN, DUE_AT), PlanningResultDto(listOf(planned), emptyList(), 0, emptyList()), null))

                // when
                val result = mvc.get().uri(PATH).exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.OK)
                assertThat(result).bodyJson().extractingPath("$.planned[0]").isEqualTo(
                    mapOf(
                        "orderNo" to "SO-1",
                        "lineNo" to 1,
                        "itemCode" to "F-LH",
                        "orderQty" to 300,
                        "reservedQty" to 100,
                        "makeQty" to 200,
                        "readyDate" to "2026-12-13",
                        "lateDays" to 1,
                    ),
                )
            }

            @Test
            fun `기다리는 일이 없으면 204 로 비어 있다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertThat(mvc.get().uri(PATH).exchange()).hasStatus(HttpStatus.NO_CONTENT)
            }
        }
    }

    @Nested
    @DisplayName("POST /api/game-clock/confirmation/confirm - 확인하고 시계를 다시 켠다")
    inner class Confirm {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `확인하면 그 일이 끝난 것으로 남고 시계가 다시 간다 (CNF-02-1)`() {
                // given
                gameClockFixture.확인을_기다리는_일(JobType.PLAN, DUE_AT)

                // when
                val result = mvc.post().uri("$PATH/confirm").exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.OK)
                assertThat(result).bodyJson().extractingPath("$.paused").isEqualTo(false)
                assertThat(gameClockFixture.경계의_일들()).extracting("jobType", "status").containsExactly(tuple("PLAN", "DONE"))
                assertThat(gameClockFixture.시계의_종류들()).containsExactly(ClockChangeType.PAUSE, ClockChangeType.RESUME)
                assertThat(mvc.get().uri(PATH).exchange()).hasStatus(HttpStatus.NO_CONTENT)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `기다리는 일이 없으면 404 와 기다리는 일이 없다는 오류를 돌려주고 시계는 멈춘 채다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = mvc.post().uri("$PATH/confirm").exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.NOT_FOUND)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("GAME_CLOCK_NO_CONFIRMATION_WAITING")
                assertThat(gameClockFixture.시계의_종류들()).containsExactly(ClockChangeType.PAUSE)
            }
        }
    }

    companion object {
        private const val PATH = "/api/game-clock/confirmation"
        private val REAL_START: LocalDateTime = LocalDateTime.of(2026, 12, 8, 23, 0)
        private val DUE_AT: LocalDateTime = LocalDateTime.of(2026, 12, 10, 5, 0)
    }
}
