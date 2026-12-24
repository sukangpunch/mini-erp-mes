package com.minierp.core.flow.facade

import com.minierp.core.erp.shipment.dto.internal.ShipmentResultDto
import com.minierp.core.erp.shipment.dto.internal.ShortLineDto
import com.minierp.core.flow.dto.internal.ConfirmationDetailDto
import com.minierp.core.flow.dto.internal.ConfirmationDto
import com.minierp.core.flow.dto.internal.ConfirmationWorkOrderDto
import com.minierp.core.flow.dto.internal.PlannedLineDto
import com.minierp.core.flow.dto.internal.PlanningResultDto
import com.minierp.core.flow.support.PendingConfirmation
import com.minierp.core.gameclock.domain.JobRunStatus
import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.domain.ScheduledJobRun
import com.minierp.core.gameclock.dto.internal.DueJobDto
import com.minierp.core.gameclock.dto.internal.GameClockStatusDto
import com.minierp.core.gameclock.event.PlanFinishedEvent
import com.minierp.core.gameclock.exception.GameClockErrorCode.NO_CONFIRMATION_WAITING
import com.minierp.core.gameclock.service.ScheduledJobRunService
import com.minierp.core.gameclock.support.GameClock
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.domain.Equipment
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.mes.workorder.dto.internal.UnfinishedWorkOrderDto
import com.minierp.core.mes.workorder.service.WorkOrderService
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.context.ApplicationEventPublisher
import java.time.LocalDate
import java.time.LocalDateTime

/** 확인을 기다리는 일의 카드와 확인의 갈래를 서비스 없이 확인한다. 정말로 동작하는지는 ConfirmationControllerTest 가 본다. */
class ConfirmationFacadeUnitTest {

    private val scheduledJobRunService = mockk<ScheduledJobRunService>()
    private val workOrderService = mockk<WorkOrderService>()
    private val equipmentService = mockk<EquipmentService>()
    private val gameClock = mockk<GameClock>()
    private val pendingConfirmation = PendingConfirmation()
    private val applicationEventPublisher = mockk<ApplicationEventPublisher>(relaxed = true)
    private val confirmationFacade = ConfirmationFacade(
        scheduledJobRunService,
        workOrderService,
        equipmentService,
        gameClock,
        pendingConfirmation,
        applicationEventPublisher,
    )

    @BeforeEach
    fun `설비와 작업지시를 준비한다`() {
        every { equipmentService.findAll() } returns listOf(Equipment(7, 1, "eq03", "사출 3호기", 350))
        every { workOrderService.findUnfinished() } returns listOf(UNFINISHED)
        every { gameClock.startWhenFree() } returns GameClockStatusDto(DUE_AT, paused = false, speed = 60)
    }

    @Nested
    @DisplayName("find - 확인을 기다리는 일의 카드를 읽는다")
    inner class Find {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `계획이면 계획한 줄과 설비로 보낼 작업지시를 함께 돌려준다 (CNF-01-1)`() {
                // given
                every { scheduledJobRunService.findWaiting() } returns waiting(JobType.PLAN)
                val plan = PlanningResultDto(listOf(PlannedLineDto("SO-1", 1, "F-LH", 300, 100, 200, LocalDate.of(2026, 12, 12), 0)), emptyList(), 0, emptyList())
                pendingConfirmation.hold(ConfirmationDetailDto(PLAN, plan, null))

                // when & then
                assertThat(confirmationFacade.find()).isEqualTo(ConfirmationDto(PLAN, MESSAGE, plan, null, listOf(WORK_ORDER)))
            }

            @Test
            fun `출하면 보낸 줄과 모자란 줄만 돌려주고 작업지시는 없다 (CNF-01-2)`() {
                // given
                val job = DueJobDto(JobType.SHIPMENT, DUE_AT)
                every { scheduledJobRunService.findWaiting() } returns waiting(JobType.SHIPMENT)
                val shipment = ShipmentResultDto(emptyList(), listOf(ShortLineDto("SO-2", 1, 20)), emptyList())
                pendingConfirmation.hold(ConfirmationDetailDto(job, null, shipment))

                // when & then
                assertThat(confirmationFacade.find()).isEqualTo(ConfirmationDto(job, MESSAGE, null, shipment, emptyList()))
            }

            @Test
            fun `core 를 다시 켜 쥐고 있던 것이 없으면 남긴 말과 작업지시만 돌려준다`() {
                // given: 기다린다는 표시는 DB 에 있다
                every { scheduledJobRunService.findWaiting() } returns waiting(JobType.PLAN)

                // when & then
                assertThat(confirmationFacade.find()).isEqualTo(ConfirmationDto(PLAN, MESSAGE, null, null, listOf(WORK_ORDER)))
            }

            @Test
            fun `기다리는 일이 없으면 null 이다`() {
                // given
                every { scheduledJobRunService.findWaiting() } returns null

                // when & then
                assertThat(confirmationFacade.find()).isNull()
            }
        }
    }

    @Nested
    @DisplayName("confirm - 확인하고 시계를 다시 켠다")
    inner class Confirm {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `계획이면 끝난 것으로 적고 계획이 끝났다고 알린 뒤 시계를 켠다 (CNF-02-1)`() {
                // given
                every { scheduledJobRunService.findWaiting() } returns waiting(JobType.PLAN)
                every { scheduledJobRunService.confirm(RUN_ID) } returns true
                pendingConfirmation.hold(ConfirmationDetailDto(PLAN, PlanningResultDto(emptyList(), emptyList(), 0, emptyList()), null))

                // when
                val status = confirmationFacade.confirm()

                // then: 끝난 것으로 적어야 거는 쪽이 이 계획의 시각으로 목록을 건다(PUB-02)
                assertThat(status.paused).isFalse()
                assertThat(pendingConfirmation.find(PLAN)).isNull()
                verifyOrder {
                    scheduledJobRunService.confirm(RUN_ID)
                    applicationEventPublisher.publishEvent(PlanFinishedEvent(DUE_AT))
                    gameClock.startWhenFree()
                }
            }

            @Test
            fun `출하면 시계만 켠다 (CNF-02-3)`() {
                // given
                every { scheduledJobRunService.findWaiting() } returns waiting(JobType.SHIPMENT)
                every { scheduledJobRunService.confirm(RUN_ID) } returns true

                // when
                confirmationFacade.confirm()

                // then
                verify(exactly = 0) { applicationEventPublisher.publishEvent(any<Any>()) }
                verify(exactly = 1) { gameClock.startWhenFree() }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `기다리는 일이 없으면 404 로 거절한다`() {
                // given
                every { scheduledJobRunService.findWaiting() } returns null

                // when & then
                assertThatThrownBy { confirmationFacade.confirm() }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode").isEqualTo(NO_CONFIRMATION_WAITING)
                verify(exactly = 0) { gameClock.startWhenFree() }
            }

            @Test
            fun `다른 곳에서 먼저 확인했으면 404 로 거절하고 다시 알리지 않는다`() {
                // given: 두 창에서 동시에 확인을 눌렀다
                every { scheduledJobRunService.findWaiting() } returns waiting(JobType.PLAN)
                every { scheduledJobRunService.confirm(RUN_ID) } returns false

                // when & then
                assertThatThrownBy { confirmationFacade.confirm() }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode").isEqualTo(NO_CONFIRMATION_WAITING)
                verify(exactly = 0) { applicationEventPublisher.publishEvent(any<Any>()) }
                verify(exactly = 0) { gameClock.startWhenFree() }
            }
        }
    }

    private fun waiting(jobType: JobType) =
        ScheduledJobRun(RUN_ID, jobType, DUE_AT, JobRunStatus.WAITING, 1, REAL, REAL, MESSAGE)

    companion object {
        private const val RUN_ID = 3L
        private const val MESSAGE = "계획 1줄, 건너뜀 0줄"
        private val DUE_AT: LocalDateTime = LocalDateTime.of(2026, 12, 10, 5, 0)
        private val REAL: LocalDateTime = LocalDateTime.of(2026, 12, 8, 23, 0)
        private val PLAN = DueJobDto(JobType.PLAN, DUE_AT)
        private val START: LocalDateTime = LocalDateTime.of(2026, 12, 10, 6, 0)
        private val END: LocalDateTime = LocalDateTime.of(2026, 12, 10, 18, 0)
        private val UNFINISHED = UnfinishedWorkOrderDto(7, "WO-1", "M-01", "S-LH", 1_040, START, END, "SO-1", 1)
        private val WORK_ORDER = ConfirmationWorkOrderDto("SO-1", 1, "eq03", "WO-1", "M-01", "S-LH", 1_040, START, END)
    }
}
