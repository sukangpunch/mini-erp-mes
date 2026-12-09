package com.minierp.core.mes.scheduling.facade

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.domain.WorkingDays
import com.minierp.core.master.dto.internal.MoldEquipmentOptionDto
import com.minierp.core.master.service.MoldService
import com.minierp.core.mes.scheduling.dto.internal.ChosenMoldEquipmentDto
import com.minierp.core.mes.scheduling.exception.SchedulingErrorCode.NO_EQUIPMENT_FOR_MOLD
import com.minierp.core.mes.scheduling.exception.SchedulingErrorCode.NO_SLOT_IN_WORK_CALENDAR
import com.minierp.core.mes.scheduling.exception.SchedulingErrorCode.NO_USABLE_MOLD
import com.minierp.core.mes.production.domain.ProductionResult
import com.minierp.core.mes.production.domain.ResultStatus
import com.minierp.core.mes.production.service.ProductionResultService
import com.minierp.core.mes.scheduling.dto.internal.ShortfallDto
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.dto.internal.LastWorkOnEquipmentDto
import com.minierp.core.mes.workorder.dto.internal.LastWorkOrderDto
import com.minierp.core.mes.workorder.dto.internal.NewWorkOrderDto
import com.minierp.core.mes.workorder.dto.internal.QueuedWorkOrderDto
import com.minierp.core.mes.workorder.service.WorkOrderService
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import io.mockk.verifyOrder
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.tuple
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * MES 의 일정 계획(금형과 설비 고르기, 지시 수량, 작업일마다의 작업지시)을 서비스 없이 확인한다.
 * 성형품(품목 20)의 금형 M-01 은 2칸에 수율 98%, eq03 에서 45초다. 계획은 2026-11-24 화요일 06시부터 넣는다.
 * 수주 줄 하나의 흐름 안에서 어떻게 쓰이는지는 LinePlanningFacadeUnitTest 와 입구의 PlanningFacadeTest 가 본다.
 */
class SchedulingFacadeUnitTest {

    private val moldService = mockk<MoldService>()
    private val workOrderService = mockk<WorkOrderService>()
    private val productionResultService = mockk<ProductionResultService>()
    private val schedulingFacade = SchedulingFacade(moldService, workOrderService, productionResultService, SETUP_MINUTES)

    @BeforeEach
    fun `잡힌 작업이 없는 공장을 준비한다`() {
        every { moldService.findOptions(SEMI) } returns listOf(MOLD_ON_EQ03)
        every { workOrderService.findLastOnEquipment(any()) } returns null
        every { workOrderService.findMoldFreeAt(any()) } returns null
        every { workOrderService.create(any()) } just runs
    }

    @Nested
    @DisplayName("choose - 금형과 설비를 함께 고른다")
    inner class Choose {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `잡힌 작업이 없으면 계획 시작 시각에 셋업부터 한다`() {
                // given: @BeforeEach 의 공장 그대로다

                // when
                val chosen = schedulingFacade.choose(SEMI, PLAN_START)

                // then
                assertThat(chosen).isEqualTo(ChosenMoldEquipmentDto(MOLD_ON_EQ03, PLAN_START, needsSetup = true))
            }

            @Test
            fun `설비에 같은 금형이 올라가 있으면 그 작업이 끝나는 때에 셋업 없이 시작한다`() {
                // given: eq03 의 마지막 작업이 M-01 로 07:39 에 끝난다
                every { workOrderService.findLastOnEquipment(EQ03) } returns LastWorkOnEquipmentDto(M01, at(24, 7, 39))
                every { workOrderService.findMoldFreeAt(M01) } returns at(24, 7, 39)

                // when
                val chosen = schedulingFacade.choose(SEMI, PLAN_START)

                // then
                assertThat(chosen.startAt).isEqualTo(at(24, 7, 39))
                assertThat(chosen.needsSetup).isFalse()
            }

            @Test
            fun `가장 일찍 시작할 수 있는 금형과 설비를 고른다`() {
                // given: M-01 은 eq03 과 eq05 에 올릴 수 있고, eq03 은 다른 금형으로 수요일 새벽까지 잡혀 있다
                val onEq05 = MOLD_ON_EQ03.copy(equipmentId = EQ05, equipmentCode = "eq05")
                every { moldService.findOptions(SEMI) } returns listOf(MOLD_ON_EQ03, onEq05)
                every { workOrderService.findLastOnEquipment(EQ03) } returns LastWorkOnEquipmentDto(moldId = 9, plannedEndAt = at(25, 2, 8))

                // when
                val chosen = schedulingFacade.choose(SEMI, PLAN_START)

                // then
                assertThat(chosen.option).isEqualTo(onEq05)
                assertThat(chosen.startAt).isEqualTo(PLAN_START)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `쓸 수 있는 금형이 없으면 SCHEDULING_NO_USABLE_MOLD 로 알린다`() {
                // given: 금형이 없거나 모두 정비 중이다
                every { moldService.findOptions(SEMI) } returns emptyList()
                every { moldService.countAvailable(SEMI) } returns 0

                // when & then
                assertThatThrownBy { schedulingFacade.choose(SEMI, PLAN_START) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(NO_USABLE_MOLD)
                assertThat(NO_USABLE_MOLD.code).isEqualTo("SCHEDULING_NO_USABLE_MOLD")
                assertThat(NO_USABLE_MOLD.status).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY)
            }

            @Test
            fun `금형은 있지만 올릴 설비가 없으면 SCHEDULING_NO_EQUIPMENT_FOR_MOLD 로 알린다`() {
                // given
                every { moldService.findOptions(SEMI) } returns emptyList()
                every { moldService.countAvailable(SEMI) } returns 1

                // when & then
                assertThatThrownBy { schedulingFacade.choose(SEMI, PLAN_START) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(NO_EQUIPMENT_FOR_MOLD)
                assertThat(NO_EQUIPMENT_FOR_MOLD.code).isEqualTo("SCHEDULING_NO_EQUIPMENT_FOR_MOLD")
                assertThat(NO_EQUIPMENT_FOR_MOLD.status).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY)
            }
        }
    }

    @Nested
    @DisplayName("plannedQtyOf - 고른 금형으로 지시 수량을 정한다")
    inner class PlannedQtyOf {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `필요 수량을 금형의 예상 수율로 나누고 캐비티 수에 맞춰 올린다`() {
                // given: 100 ÷ 0.98 = 102.04 → 103 → 2칸이라 104
                val chosen = ChosenMoldEquipmentDto(MOLD_ON_EQ03, PLAN_START, needsSetup = true)

                // when
                val plannedQty = schedulingFacade.plannedQtyOf(100, chosen)

                // then
                assertThat(plannedQty).isEqualTo(104)
            }
        }
    }

    @Nested
    @DisplayName("createWorkOrders - 지시 수량을 작업일마다의 작업지시로 나눠 만든다")
    inner class CreateWorkOrders {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `셋업 60분 뒤에 52사이클을 찍는 작업지시를 만들고 그 자리를 돌려준다`() {
                // given
                val chosen = ChosenMoldEquipmentDto(MOLD_ON_EQ03, PLAN_START, needsSetup = true)

                // when
                val slots = schedulingFacade.createWorkOrders(PRODUCTION_ORDER, chosen, PLAN_START, 104, WORKING_DAYS)

                // then: 06:00 + 셋업 60분 + 52사이클 × 45초 = 07:39
                assertThat(slots.map { it.workDate }).containsExactly(day(24))
                verify { workOrderService.create(listOf(NewWorkOrderDto(PRODUCTION_ORDER, EQ03, M01, day(24), at(24, 6, 0), at(24, 7, 39), 104))) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `근무 달력 안에 다 넣지 못하면 SCHEDULING_NO_SLOT_IN_WORK_CALENDAR 로 알리고 작업지시를 만들지 않는다`() {
                // given: 근무일이 하나도 없다
                val chosen = ChosenMoldEquipmentDto(MOLD_ON_EQ03, PLAN_START, needsSetup = true)

                // when & then
                assertThatThrownBy { schedulingFacade.createWorkOrders(PRODUCTION_ORDER, chosen, PLAN_START, 104, WorkingDays(emptyList())) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(NO_SLOT_IN_WORK_CALENDAR)
                assertThat(NO_SLOT_IN_WORK_CALENDAR.code).isEqualTo("SCHEDULING_NO_SLOT_IN_WORK_CALENDAR")
                assertThat(NO_SLOT_IN_WORK_CALENDAR.status).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY)
                verify(exactly = 0) { workOrderService.create(any()) }
            }
        }
    }

    @Nested
    @DisplayName("findShortfalls - 05:00 계획이 이어 붙일 모자란 생산오더를 찾는다")
    inner class FindShortfalls {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `끝난 작업지시로 모자라면 모자란 양품을 수율로 나눠 칸 수의 배수로 올린 수량을 돌려준다`() {
                // given: 필요 100개, 104개를 다 찍었고 양품이 94개다
                every { workOrderService.findLastOfUnfinishedProductionOrders(day(25)) } returns
                    listOf(last(WorkOrderStatus.CLOSED, requiredQty = 100, plannedQty = 104))
                every { productionResultService.sumGoodQty(PRODUCTION_ORDER) } returns 94

                // when
                val shortfalls = schedulingFacade.findShortfalls(at(25, 5, 0))

                // then: 6 ÷ 0.98 = 6.1 → 7 → 8
                assertThat(shortfalls).containsExactly(ShortfallDto(PRODUCTION_ORDER, "SO-1", 1, EQ03, M01, 2, BigDecimal("45"), appendQty = 8))
                verify(exactly = 0) { productionResultService.findByWorkOrderId(any()) }
            }

            @Test
            fun `도는 작업지시는 작업일이 끝날 때까지 최대 속도로 더 찍을 양을 빼고 셈한다`() {
                // given: 조각 4 질문의 숫자. 2칸, 40초, 수율 0.96. 1,040개 가운데 740개를 찍어 양품 700개다
                every { workOrderService.findLastOfUnfinishedProductionOrders(day(25)) } returns
                    listOf(questionLast(WorkOrderStatus.RUNNING, workDate = day(24)))
                every { productionResultService.findByWorkOrderId(WORK_ORDER) } returns listOf(produced(740))
                every { productionResultService.sumGoodQty(PRODUCTION_ORDER) } returns 700

                // when
                val shortfalls = schedulingFacade.findShortfalls(at(25, 5, 0))

                // then: 남은 1시간에 180개. 1,000 - 700 - 180 = 120 → ÷ 0.96 = 125 → 126
                assertThat(shortfalls).extracting("appendQty").containsExactly(126L)
            }

            @Test
            fun `남은 시간에 모자란 것을 다 찍을 수 있으면 돌려주지 않는다`() {
                // given: 양품이 820개라 남은 1시간의 180개로 1,000개가 된다
                every { workOrderService.findLastOfUnfinishedProductionOrders(day(25)) } returns
                    listOf(questionLast(WorkOrderStatus.RUNNING, workDate = day(24)))
                every { productionResultService.findByWorkOrderId(WORK_ORDER) } returns listOf(produced(860))
                every { productionResultService.sumGoodQty(PRODUCTION_ORDER) } returns 820

                // when & then
                assertThat(schedulingFacade.findShortfalls(at(25, 5, 0))).isEmpty()
            }

            @Test
            fun `작업일이 이미 지난 작업지시는 마감을 기다려도 더 찍지 못한다고 본다`() {
                // given: 11-23 작업일의 것이 아직 도는 중으로 남아 있다
                every { workOrderService.findLastOfUnfinishedProductionOrders(day(25)) } returns
                    listOf(questionLast(WorkOrderStatus.RUNNING, workDate = day(23)))
                every { productionResultService.sumGoodQty(PRODUCTION_ORDER) } returns 700

                // when
                val shortfalls = schedulingFacade.findShortfalls(at(25, 5, 0))

                // then: 300 ÷ 0.96 = 312.5 → 313 → 314
                assertThat(shortfalls).extracting("appendQty").containsExactly(314L)
            }
        }
    }

    @Nested
    @DisplayName("appendShortfall - 모자란 것을 다음 작업일의 맨 앞에 붙이고 그 설비의 작업을 민다")
    inner class AppendShortfall {

        private val created = slot<List<NewWorkOrderDto>>()

        @BeforeEach
        fun `만드는 작업지시를 붙잡는다`() {
            every { workOrderService.create(capture(created)) } just runs
            every { workOrderService.cancelQueuedFrom(EQ03, day(25)) } returns 1
        }

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `같은 금형이 올라가 있으면 셋업 없이 맨 앞에 붙이고 잡혀 있던 작업은 그 뒤로 밀며 금형이 바뀌면 셋업을 둔다`() {
                // given: eq03 의 11-24 마지막 금형이 M-01 이다. 11-25 06:00 에 M-02 로 200개가 잡혀 있었다
                every { workOrderService.findQueuedFrom(EQ03, day(25)) } returns listOf(QueuedWorkOrderDto(30, M02, 200, at(25, 6, 0), 2, FORTY_FIVE))
                every { workOrderService.findLastOnEquipment(EQ03) } returns LastWorkOnEquipmentDto(M01, at(25, 6, 0))

                // when
                schedulingFacade.appendShortfall(shortfall(appendQty = 8), PLAN_START_25, WORKING_DAYS)

                // then: 4사이클 × 45초 = 3분. 밀린 것은 셋업 60분 + 100사이클 × 45초 = 75분
                verifyOrder {
                    workOrderService.cancelQueuedFrom(EQ03, day(25))
                    workOrderService.create(any())
                }
                assertThat(created.captured).containsExactly(
                    NewWorkOrderDto(PRODUCTION_ORDER, EQ03, M01, day(25), at(25, 6, 0), at(25, 6, 3), 8),
                    NewWorkOrderDto(30, EQ03, M02, day(25), at(25, 6, 3), at(25, 8, 18), 200),
                )
            }

            @Test
            fun `다른 금형이 올라가 있으면 붙이는 것에 셋업을 둔다`() {
                // given: eq03 의 11-24 마지막 금형이 M-02 이고 뒤에 잡힌 것이 없다
                every { workOrderService.findQueuedFrom(EQ03, day(25)) } returns emptyList()
                every { workOrderService.findLastOnEquipment(EQ03) } returns LastWorkOnEquipmentDto(M02, at(25, 6, 0))

                // when
                schedulingFacade.appendShortfall(shortfall(appendQty = 8), PLAN_START_25, WORKING_DAYS)

                // then
                assertThat(created.captured).containsExactly(NewWorkOrderDto(PRODUCTION_ORDER, EQ03, M01, day(25), at(25, 6, 0), at(25, 7, 3), 8))
            }

            @Test
            fun `한 생산오더의 며칠짜리 작업은 하나로 이어 다시 나눈다`() {
                // given: 11-25 하루를 다 채운 3,840개와 11-26 의 20개가 같은 생산오더, 같은 금형이다
                every { workOrderService.findQueuedFrom(EQ03, day(25)) } returns listOf(
                    QueuedWorkOrderDto(30, M01, 3840, at(25, 6, 0), 2, FORTY_FIVE),
                    QueuedWorkOrderDto(30, M01, 20, at(26, 6, 0), 2, FORTY_FIVE),
                )
                every { workOrderService.findLastOnEquipment(EQ03) } returns LastWorkOnEquipmentDto(M01, at(25, 6, 0))

                // when
                schedulingFacade.appendShortfall(shortfall(appendQty = 8), PLAN_START_25, WORKING_DAYS)

                // then: 06:03 부터 11-25 에 1,916사이클, 남은 14사이클(28개)이 11-26 에 하나로 간다
                assertThat(created.captured).containsExactly(
                    NewWorkOrderDto(PRODUCTION_ORDER, EQ03, M01, day(25), at(25, 6, 0), at(25, 6, 3), 8),
                    NewWorkOrderDto(30, EQ03, M01, day(25), at(25, 6, 3), at(26, 6, 0), 3832),
                    NewWorkOrderDto(30, EQ03, M01, day(26), at(26, 6, 0), LocalDateTime.of(2026, 11, 26, 6, 10, 30), 28),
                )
            }

            @Test
            fun `밀린 작업은 원래 시작하던 때보다 앞당기지 않는다`() {
                // given: 12:00 의 작업은 금형이 비기를 기다려 그때 잡힌 것이다
                every { workOrderService.findQueuedFrom(EQ03, day(25)) } returns listOf(QueuedWorkOrderDto(30, M02, 80, at(25, 12, 0), 2, FORTY_FIVE))
                every { workOrderService.findLastOnEquipment(EQ03) } returns LastWorkOnEquipmentDto(M01, at(25, 6, 0))

                // when
                schedulingFacade.appendShortfall(shortfall(appendQty = 8), PLAN_START_25, WORKING_DAYS)

                // then: 12:00 에 셋업을 시작해 13:00 부터 40사이클
                assertThat(created.captured).extracting("plannedStartAt", "plannedEndAt")
                    .containsExactly(tuple(at(25, 6, 0), at(25, 6, 3)), tuple(at(25, 12, 0), at(25, 13, 30)))
            }
        }
    }

    // 11-24 작업일에 eq03 이 M-01 로 찍은 생산오더 12 의 마지막 작업지시
    private fun last(
        status: WorkOrderStatus,
        requiredQty: Long,
        plannedQty: Long,
    ) = LastWorkOrderDto(
        PRODUCTION_ORDER, "SO-1", 1, requiredQty, WORK_ORDER, EQ03, M01, day(24), status, plannedQty,
        at(24, 6, 0), at(24, 7, 39), 2, BigDecimal("0.98"), FORTY_FIVE,
    )

    // 조각 4 질문의 M-03 과 금형 X. 2칸, 40초, 수율 0.96, 필요 1,000개, 지시 1,040개
    private fun questionLast(
        status: WorkOrderStatus,
        workDate: LocalDate,
    ) = LastWorkOrderDto(
        PRODUCTION_ORDER, "SO-1", 1, 1000, WORK_ORDER, EQ03, M01, workDate, status, 1040,
        workDate.atTime(6, 0), workDate.plusDays(1).atTime(6, 0), 2, BigDecimal("0.96"), BigDecimal("40"),
    )

    private fun produced(producedQty: Long) =
        ProductionResult(WORK_ORDER, shiftId = 1, cycleCount = producedQty / 2, producedQty, defectQty = 0, goodQty = producedQty, ResultStatus.OPEN, null)

    private fun shortfall(appendQty: Long) = ShortfallDto(PRODUCTION_ORDER, "SO-1", 1, EQ03, M01, 2, FORTY_FIVE, appendQty)

    companion object {
        private const val SETUP_MINUTES = 60L
        private const val SEMI = 20L
        private const val PRODUCTION_ORDER = 12L
        private const val M01 = 1L
        private const val M02 = 2L
        private const val EQ03 = 3L
        private const val EQ05 = 5L
        private const val WORK_ORDER = 7L

        private val PLAN_START: LocalDateTime = LocalDateTime.of(2026, 11, 24, 6, 0)
        private val PLAN_START_25: LocalDateTime = LocalDateTime.of(2026, 11, 25, 6, 0)
        private val FORTY_FIVE = BigDecimal("45")
        private val WORKING_DAYS = WorkingDays(listOf(day(24), day(25), day(26), day(27), day(30)))
        private val MOLD_ON_EQ03 = MoldEquipmentOptionDto(M01, "M-01", EQ03, "eq03", cavityCount = 2, BigDecimal("0.98"), BigDecimal("45"))

        private fun day(dayOfMonth: Int): LocalDate = LocalDate.of(2026, 11, dayOfMonth)

        private fun at(
            dayOfMonth: Int,
            hour: Int,
            minute: Int,
        ): LocalDateTime = LocalDateTime.of(2026, 11, dayOfMonth, hour, minute)
    }
}
