package com.minierp.core.flow.facade

import com.minierp.core.mes.dispatch.infrastructure.MqttRetainedPublisher
import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.MovableClock
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.dto.internal.DueJobDto
import com.minierp.core.flow.dto.internal.WakeResultDto
import com.minierp.core.flow.support.PendingConfirmation
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.mes.workorder.service.WorkOrderService
import com.minierp.core.gameclock.fixture.GameClockFixture
import com.minierp.core.gameclock.service.GameClockChangeService
import com.minierp.core.gameclock.service.ScheduledJobRunService
import com.minierp.core.gameclock.support.GameClock
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.master.service.ShiftService
import com.minierp.core.erp.planning.fixture.PlanningFixture
import com.minierp.core.mes.workorder.fixture.WorkOrderFixture
import com.minierp.core.erp.planning.service.PlanningLockService
import com.minierp.core.mes.production.facade.ProductionResultFacade
import com.minierp.core.mes.production.fixture.ProductionFixture
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.shipment.facade.ShipmentFacade
import com.minierp.core.erp.shipment.fixture.ShipmentFixture
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.tuple
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.context.ApplicationEventPublisher
import com.minierp.core.mes.collector.infrastructure.CollectorBacklog
import org.springframework.transaction.support.TransactionTemplate
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * 경비원이 실제 Oracle 에서 경계의 일을 돌리고 기록을 남기는지 본다. 시나리오(docs/domain/scenarios/game-clock.md)의 CLK-06, CLK-08 을 옮긴 것이다.
 * 일마다 따로 커밋하므로 롤백으로 감싸지 않고 끝난 뒤에 지운다.
 *
 * 게임 시계는 테스트마다 새로 만든다. 실제 시계를 테스트가 옮겨 시간이 흐른 것처럼 하고, 저장한 시계의 줄을 처음부터 읽게 한다.
 * 계획, 실적, 출하는 스프링이 만든 것을 그대로 쓴다. 수주를 넣는 것만 멈춘 시계(11-23 09:00)로 한다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest
class ScheduledJobFacadeTest {

    @Autowired
    lateinit var planningFacade: PlanningFacade

    @Autowired
    lateinit var productionResultFacade: ProductionResultFacade

    @Autowired
    lateinit var shipmentFacade: ShipmentFacade

    @Autowired
    lateinit var scheduledJobRunService: ScheduledJobRunService

    @Autowired
    lateinit var gameClockChangeService: GameClockChangeService

    @Autowired
    lateinit var shiftService: ShiftService

    @Autowired
    lateinit var salesOrderService: SalesOrderService

    @Autowired
    lateinit var workOrderService: WorkOrderService

    @Autowired
    lateinit var equipmentService: EquipmentService

    @Autowired
    lateinit var planningLockService: PlanningLockService

    @Autowired
    lateinit var transactionTemplate: TransactionTemplate

    @Autowired
    lateinit var applicationEventPublisher: ApplicationEventPublisher

    @Autowired
    lateinit var collectorBacklog: CollectorBacklog

    @Autowired
    lateinit var mqttRetainedPublisher: MqttRetainedPublisher

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var planningFixture: PlanningFixture

    @Autowired
    lateinit var workOrderFixture: WorkOrderFixture

    @Autowired
    lateinit var productionFixture: ProductionFixture

    @Autowired
    lateinit var shipmentFixture: ShipmentFixture

    @Autowired
    lateinit var gameClockFixture: GameClockFixture

    private val realClock = MovableClock(REAL_START)
    private lateinit var scheduledJobFacade: ScheduledJobFacade
    private lateinit var confirmationFacade: ConfirmationFacade
    private var finishedId: Long = 0
    private var customerId: Long = 0

    @BeforeEach
    fun `작은 공장과 교대를 넣고 게임 시계를 11-23 새벽 4시에서 배속 1 로 시작한다`() {
        customerId = masterFixture.고객("A사")
        finishedId = masterFixture.완제품("F-LH")
        val semiId = masterFixture.반제품("S-LH")
        masterFixture.자재명세(finishedId, semiId)
        masterFixture.금형을_올릴_수_있다(masterFixture.금형("M-01", semiId), masterFixture.사출기("eq03"), cycleTimeSec = "45")
        masterFixture.금형을_올릴_수_있다(masterFixture.받침대("J-01", finishedId), masterFixture.조립기("as01"), cycleTimeSec = "30")
        masterFixture.근무_달력(LocalDate.of(2026, 11, 23), LocalDate.of(2026, 12, 18))
        masterFixture.교대()

        gameClockChangeService.record(ClockChangeType.START, REAL_START, GAME_START, speed = 1)
        val gameClock = GameClock(
            gameClockChangeService,
            realClock,
            autoStart = false,
            speed = 1,
            catchUpMonths = 0,
            catchUpSpeed = 1,
            startPaused = false,
        )
        // 경비원과 확인이 같은 시계와 같은 카드를 쥔다
        val pendingConfirmation = PendingConfirmation()
        scheduledJobFacade = ScheduledJobFacade(
            planningFacade,
            productionResultFacade,
            shipmentFacade,
            scheduledJobRunService,
            gameClockChangeService,
            shiftService,
            gameClock,
            collectorBacklog,
            pendingConfirmation,
            applicationEventPublisher,
            "05:00",
            Duration.ofSeconds(10),
        )
        confirmationFacade = ConfirmationFacade(
            scheduledJobRunService,
            workOrderService,
            equipmentService,
            gameClock,
            pendingConfirmation,
            applicationEventPublisher,
        )
    }

    @AfterEach
    fun `넣은 것을 지운다`() {
        gameClockFixture.시계를_지운다()
        masterFixture.계획과_기준정보를_지운다()
    }

    @Nested
    @DisplayName("wake - 지나간 경계의 일과 매분 실적을 돌린다")
    inner class Wake {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `밀린 경계를 시각 순으로 한 번씩 돌리고 일마다 끝난 기록을 남긴다`() {
                // given: CLK-06-1. 주문이 없어 계획도 출하도 카드 없이 지나간다(CNF-01-3)

                // when: 게임 11-23 06:10 에 깨어난다
                val result = wakeAt(game(11, 23, 6, 10), lastRecalculatedMinute = null)

                // then: 계획 05:00 → 교대 마감 06:00 → 출하 06:00 이 돌고, 끝으로 매분 실적이 06:10 으로 돈다
                assertThat(result.ran).containsExactly(
                    DueJobDto(JobType.PLAN, game(11, 23, 5, 0)),
                    DueJobDto(JobType.SHIFT_CLOSE, game(11, 23, 6, 0)),
                    DueJobDto(JobType.SHIPMENT, game(11, 23, 6, 0)),
                )
                assertThat(result.failed).isNull()
                assertThat(result.waiting).isNull()
                assertThat(result.recalculatedMinute).isEqualTo(game(11, 23, 6, 10))
                assertThat(gameClockFixture.경계의_일들()).extracting("jobType", "dueAt", "status", "attemptCount").containsExactly(
                    tuple("PLAN", game(11, 23, 5, 0), "DONE", 1L),
                    tuple("SHIFT_CLOSE", game(11, 23, 6, 0), "DONE", 1L),
                    tuple("SHIPMENT", game(11, 23, 6, 0), "DONE", 1L),
                )
            }

            @Test
            fun `계획할 줄이 있으면 계획을 해 두고 시계를 멈춘 채 확인을 기다리며, 확인하면 끝난 것으로 남고 뒤의 경계가 이어 돈다 (CNF-01-1, CNF-02-1)`() {
                // given: A사가 F-LH 100개를 납기 12-04 로 주문했다
                order(dueDate = LocalDate.of(2026, 12, 4))

                // when: 06:10 에 깨어나 계획 카드가 뜬다
                val waiting = wakeAt(game(11, 23, 6, 10), lastRecalculatedMinute = null)

                // then: 계획은 DB 에 들어갔고 뒤의 경계는 돌지 않았다. 시계는 멈춘 채다
                assertThat(waiting.ran).containsExactly(DueJobDto(JobType.PLAN, game(11, 23, 5, 0)))
                assertThat(waiting.waiting).isEqualTo(DueJobDto(JobType.PLAN, game(11, 23, 5, 0)))
                assertThat(gameClockFixture.경계의_일들()).extracting("jobType", "status").containsExactly(tuple("PLAN", "WAITING"))
                assertThat(gameClockFixture.시계의_종류들()).containsExactly(ClockChangeType.START, ClockChangeType.PAUSE)
                assertThat(planningFixture.생산오더들()).hasSize(2)
                assertThat(checkNotNull(confirmationFacade.find()).plan?.planned).hasSize(1)

                // when: 기다리는 동안 다시 깨워도 아무것도 돌지 않는다(CNF-04-1)
                assertThat(wakeAt(game(11, 23, 6, 10), waiting.recalculatedMinute).ran).isEmpty()

                // when: 확인한 뒤 다시 깨어난다
                confirmationFacade.confirm()
                val result = wakeAt(game(11, 23, 6, 10), waiting.recalculatedMinute)

                // then
                assertThat(result.ran).extracting("jobType").containsExactly(JobType.SHIFT_CLOSE, JobType.SHIPMENT)
                assertThat(gameClockFixture.경계의_일들()).extracting("jobType", "status").containsExactly(
                    tuple("PLAN", "DONE"),
                    tuple("SHIFT_CLOSE", "DONE"),
                    tuple("SHIPMENT", "DONE"),
                )
            }

            @Test
            fun `경계에서 시계를 멈추고 일을 돌린 뒤 다시 켜서 멈춘 줄과 다시 간 줄이 남는다 (CNF-06-1)`() {
                // given: 이 테스트의 core 는 대기열에서 꺼내 받지 않으므로 기다릴 것이 없다. 주문이 없어 카드도 없다

                // when
                wakeAt(game(11, 23, 6, 10), lastRecalculatedMinute = null)

                // then
                assertThat(gameClockFixture.시계의_종류들()).containsExactly(ClockChangeType.START, ClockChangeType.PAUSE, ClockChangeType.RESUME)
            }

            @Test
            fun `밀린 경계가 없으면 시계를 멈추지 않는다`() {
                // given: 05:00 전이라 지난 경계가 없다
                order(dueDate = LocalDate.of(2026, 12, 4))

                // when
                wakeAt(game(11, 23, 4, 30), lastRecalculatedMinute = null)

                // then
                assertThat(gameClockFixture.시계의_종류들()).containsExactly(ClockChangeType.START)
            }

            @Test
            fun `브로커에 붙어 있지 않아도 계획은 끝난 것으로 남고 06시의 교대 마감과 출하가 돈다 (PUB-04-1)`() {
                // given: 이 테스트의 core 는 브로커에 붙지 않는다(src/test/resources/config/application.yml)
                order(dueDate = LocalDate.of(2026, 12, 4))
                assertThat(mqttRetainedPublisher.isConnected()).isFalse()

                // when: 계획 카드를 확인한 뒤 이어 깨어난다
                val waiting = wakeAt(game(11, 23, 6, 10), lastRecalculatedMinute = null)
                confirmationFacade.confirm()
                val result = wakeAt(game(11, 23, 6, 10), waiting.recalculatedMinute)

                // then: 목록을 걸지 못한 것이 계획을 실패로 만들지 않는다
                assertThat(result.failed).isNull()
                assertThat(gameClockFixture.경계의_일들()).extracting("jobType", "status").containsExactly(
                    tuple("PLAN", "DONE"),
                    tuple("SHIFT_CLOSE", "DONE"),
                    tuple("SHIPMENT", "DONE"),
                )
            }

            @Test
            fun `꺼져 있던 사흘을 한 번에 깨워도 계획에서 출하까지 이어지고 경계마다 한 번씩 돈다`() {
                // given: CLK-06-3. 납기 11-26 의 주문을 11-23 06:10 의 깨움이 계획했다. 그 뒤 사출과 조립의 기록이 들어왔다
                val orderNo = order(dueDate = LocalDate.of(2026, 11, 26))
                val planned = wakeAt(game(11, 23, 6, 10), lastRecalculatedMinute = null)
                confirmationFacade.confirm()
                val first = wakeAt(game(11, 23, 6, 10), planned.recalculatedMinute)
                record("S-LH", count = 52, everySec = 45)
                record("F-LH", count = 100, everySec = 30)

                // when: 다음 깨움은 사흘 뒤인 11-26 06:10 이다
                val result = wakeAt(game(11, 26, 6, 10), first.recalculatedMinute)

                // then: 교대 마감이 성형품과 완제품을 재고에 넣고, 납기일 06:00 의 출하가 100개를 보내 출하 카드가 뜬다
                assertThat(result.failed).isNull()
                assertThat(result.waiting).isEqualTo(DueJobDto(JobType.SHIPMENT, game(11, 26, 6, 0)))
                assertThat(shipmentFixture.출하들()).extracting("orderNo", "qty").containsExactly(tuple(orderNo, 100L))
                assertThat(shipmentFixture.수주_줄의_상태(orderNo)).isEqualTo("SHIPPED")
                // 11-23 04:00 부터 11-26 06:10 까지: 계획 4번, 교대 마감 7번, 출하 7번이 한 번씩 돌았다. 마지막 출하만 확인을 기다린다
                val runs = gameClockFixture.경계의_일들()
                assertThat(runs.groupingBy { it.jobType }.eachCount()).isEqualTo(mapOf("PLAN" to 4, "SHIFT_CLOSE" to 7, "SHIPMENT" to 7))
                assertThat(runs).allSatisfy { assertThat(it.attemptCount).isEqualTo(1L) }
                assertThat(runs.filter { it.status != "DONE" }).extracting("jobType", "dueAt", "status")
                    .containsExactly(tuple("SHIPMENT", game(11, 26, 6, 0), "WAITING"))
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `계획이 실행 중이라 물러나면 실패로 남기고 뒤의 경계는 돌지 않으며 다음 깨움에 그 경계부터 다시 돈다`() {
                // given: CLK-08-1. 다른 계획이 열쇠를 쥐고 있다
                order(dueDate = LocalDate.of(2026, 12, 4))

                // when: 열쇠를 쥔 동안 06:10 에 깨어나고, 풀린 뒤 06:11 에 다시 깨어난다
                val failed = transactionTemplate.execute {
                    planningLockService.acquire()
                    // 같은 스레드에서 부르면 열쇠를 쥔 트랜잭션에 합쳐지므로 다른 스레드에서 깨운다
                    wakeInAnotherThread(game(11, 23, 6, 10))
                }.let(::checkNotNull)
                val retried = wakeAt(game(11, 23, 6, 11), failed.recalculatedMinute)

                // then: 처음 깨움은 계획에서 멈추고 매분 실적도 돌지 않았다. 다음 깨움이 계획부터 다시 돌아 확인을 기다린다
                assertThat(failed.ran).isEmpty()
                assertThat(failed.failed).isEqualTo(DueJobDto(JobType.PLAN, game(11, 23, 5, 0)))
                assertThat(failed.recalculatedMinute).isNull()
                assertThat(retried.ran).extracting("jobType").containsExactly(JobType.PLAN)
                assertThat(gameClockFixture.경계의_일들()).extracting("jobType", "status", "attemptCount")
                    .containsExactly(tuple("PLAN", "WAITING", 2L))
            }
        }
    }

    // A사의 F-LH 100개를 주문하고 수주번호를 돌려준다
    private fun order(dueDate: LocalDate): String {
        val line = NewSalesOrderLineDto(finishedId, "F-LH", 100, dueDate)
        return salesOrderService.register(NewSalesOrderDto(customerId, null, FixedClockConfiguration.NOW, listOf(line))).orderNo
    }

    // 그 품목의 작업지시가 잡힌 날 07:00 부터 everySec 초마다 count 번 찍은 기록이 들어왔다
    private fun record(
        itemCode: String,
        count: Long,
        everySec: Long,
    ) {
        val workDate = workOrderFixture.작업지시들().single { it.itemCode == itemCode }.workDate
        productionFixture.사이클(productionFixture.작업지시(itemCode, workDate), count, from = workDate.atTime(7, 0), everySec = everySec)
    }

    // 실제 시계를 옮겨 게임 시각이 at 이 되게 한 뒤 깨운다. 배속 1 이라 옮긴 만큼 흐른다
    private fun wakeAt(
        at: LocalDateTime,
        lastRecalculatedMinute: LocalDateTime?,
    ) = moveTo(at).let { scheduledJobFacade.wake(lastRecalculatedMinute) }

    private fun wakeInAnotherThread(at: LocalDateTime) = moveTo(at).let {
        val pool = Executors.newSingleThreadExecutor()
        try {
            pool.submit<WakeResultDto> { scheduledJobFacade.wake(null) }.get(60, TimeUnit.SECONDS)
        } finally {
            pool.shutdownNow()
        }
    }

    private fun moveTo(at: LocalDateTime) = realClock.moveTo(REAL_START.plus(Duration.between(GAME_START, at)))

    companion object {
        private val REAL_START: LocalDateTime = LocalDateTime.of(2026, 12, 3, 10, 0)
        private val GAME_START: LocalDateTime = LocalDateTime.of(2026, 11, 23, 4, 0)

        private fun game(
            month: Int,
            dayOfMonth: Int,
            hour: Int,
            minute: Int,
        ): LocalDateTime = LocalDateTime.of(2026, month, dayOfMonth, hour, minute)
    }
}
