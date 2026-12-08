package com.minierp.core.mes.scheduling.facade

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.domain.WorkingDays
import com.minierp.core.master.dto.internal.MoldEquipmentOptionDto
import com.minierp.core.master.service.MoldService
import com.minierp.core.mes.scheduling.dto.internal.ChosenMoldEquipmentDto
import com.minierp.core.mes.scheduling.exception.SchedulingErrorCode.NO_EQUIPMENT_FOR_MOLD
import com.minierp.core.mes.scheduling.exception.SchedulingErrorCode.NO_SLOT_IN_WORK_CALENDAR
import com.minierp.core.mes.scheduling.exception.SchedulingErrorCode.NO_USABLE_MOLD
import com.minierp.core.mes.workorder.dto.internal.LastWorkOnEquipmentDto
import com.minierp.core.mes.workorder.dto.internal.NewWorkOrderDto
import com.minierp.core.mes.workorder.service.WorkOrderService
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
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
    private val schedulingFacade = SchedulingFacade(moldService, workOrderService, SETUP_MINUTES)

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

    companion object {
        private const val SETUP_MINUTES = 60L
        private const val SEMI = 20L
        private const val PRODUCTION_ORDER = 12L
        private const val M01 = 1L
        private const val EQ03 = 3L
        private const val EQ05 = 5L

        private val PLAN_START: LocalDateTime = LocalDateTime.of(2026, 11, 24, 6, 0)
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
