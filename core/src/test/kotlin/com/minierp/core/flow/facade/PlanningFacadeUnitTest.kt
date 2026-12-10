package com.minierp.core.flow.facade

import com.minierp.core.flow.dto.internal.LinePlanDto
import com.minierp.core.flow.dto.internal.PlannedLineDto
import com.minierp.core.global.config.ClockConfig
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.domain.WorkingDays
import com.minierp.core.master.service.WorkCalendarService
import com.minierp.core.erp.planning.exception.PlanningErrorCode.ALREADY_RUNNING
import com.minierp.core.mes.scheduling.exception.SchedulingErrorCode.NO_USABLE_MOLD
import com.minierp.core.mes.scheduling.dto.internal.ShortfallDto
import com.minierp.core.mes.scheduling.facade.SchedulingFacade
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.MOLD_BOOKED_ON_OTHER_EQUIPMENT
import com.minierp.core.erp.planning.service.PlanningLockService
import com.minierp.core.erp.salesorder.dto.internal.OpenSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import io.mockk.verifyOrder
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.tuple
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 계획의 흐름을 서비스 없이 확인한다. 스프링도 DB도 띄우지 않는다.
 * 시계를 바꿔 끼울 수 있어, 통합 테스트(PlanningFacadeTest)의 멈춘 날짜로는 볼 수 없는 경우를 여기서 본다.
 * 줄 하나를 계획하는 일은 LinePlanningFacadeUnitTest 가 본다.
 */
class PlanningFacadeUnitTest {

    private val linePlanningFacade = mockk<LinePlanningFacade>()
    private val salesOrderService = mockk<SalesOrderService>()
    private val workCalendarService = mockk<WorkCalendarService>()
    private val planningLockService = mockk<PlanningLockService>()
    private val schedulingFacade = mockk<SchedulingFacade>()
    private val shortfallPlanningFacade = mockk<ShortfallPlanningFacade>()

    @BeforeEach
    fun `다른 계획이 돌고 있지 않고 모자란 생산오더가 없다고 답하게 한다`() {
        every { planningLockService.acquire() } just runs
        every { schedulingFacade.findShortfalls(any()) } returns emptyList()
    }

    @Nested
    @DisplayName("plan - 쌓인 수주 줄을 계획한다")
    inner class Plan {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `계획하는 날부터 14일째의 납기까지를 계획 기간으로 본다`() {
                // given: 계획하는 날은 11-23 이다
                stubLines()

                // when
                facadeAt(NOV_23_09).plan()

                // then: 계획할 줄도, 남겨 둘 줄도 12-07 을 기준으로 가른다
                verify { salesOrderService.findOpenLinesDueBy(LocalDate.of(2026, 12, 7)) }
                verify { salesOrderService.countOpenLinesDueAfter(LocalDate.of(2026, 12, 7)) }
            }

            @Test
            fun `남겨 둔 수주 줄은 납기가 가까워진 날에 계획된다`() {
                // given: 납기가 2027-02-20 인 줄. 11-23 에는 계획 기간 밖이었다
                val line = line(1, dueDate = LocalDate.of(2027, 2, 20))
                every { salesOrderService.findOpenLinesDueBy(LocalDate.of(2027, 2, 22)) } returns listOf(line)
                every { salesOrderService.countOpenLinesDueAfter(any()) } returns 0
                every { workCalendarService.findWorkingDaysAfter(any()) } returns WORKING_DAYS
                every { linePlanningFacade.plan(any(), any(), any()) } answers { readyOn(secondArg<LocalDateTime>().toLocalDate()) }

                // when: 2027-02-08 에 계획한다. 그날부터 14일째는 02-22 다
                val result = facadeAt(LocalDateTime.of(2027, 2, 8, 9, 0)).plan()

                // then
                assertThat(result.planned).extracting("lineNo").containsExactly(1L)
            }

            @Test
            fun `계획한 줄을 계획한 시각, 그날 뒤의 근무일들과 함께 넘기고 품목, 예약, 생산 수량, 준비되는 날을 결과에 담는다 (CNF-01-1)`() {
                // given: 100개 가운데 30개를 재고에서 잡았고 목요일에 준비된다고 한다
                val line = line(1, dueDate = NOV_27)
                stubLines(line)
                every { linePlanningFacade.plan(any(), any(), any()) } returns LinePlanDto(LocalDate.of(2026, 11, 26), reservedQty = 30)

                // when
                val result = facadeAt(NOV_23_09).plan()

                // then: 근무 달력은 계획한 날의 뒤를 한 번만 읽는다. 생산 수량은 주문 수량에서 예약을 뺀 것이다
                verify { linePlanningFacade.plan(line, NOV_23_09, WORKING_DAYS) }
                verify(exactly = 1) { workCalendarService.findWorkingDaysAfter(NOV_23_09.toLocalDate()) }
                assertThat(result.planned).containsExactly(
                    PlannedLineDto(ORDER_NO, 1, "F-LH", orderQty = 100, reservedQty = 30, makeQty = 70, LocalDate.of(2026, 11, 26), lateDays = 0),
                )
                assertThat(result.skipped).isEmpty()
            }

            @Test
            fun `지금을 넘기면 시계 대신 그 시각으로 계획한다`() {
                // given: 시계는 11-23 09시지만, 경비원이 밀린 11-25 05:00 의 계획을 돌린다(CLK-06)
                stubLines()

                // when
                facadeAt(NOV_23_09).plan(LocalDateTime.of(2026, 11, 25, 5, 0))

                // then: 05:00 은 11-24 작업일이라 그 뒤의 근무일을 읽는다
                verify { workCalendarService.findWorkingDaysAfter(LocalDate.of(2026, 11, 24)) }
                verify { salesOrderService.findOpenLinesDueBy(LocalDate.of(2026, 12, 9)) }
            }

            @Test
            fun `새벽에 계획하면 근무일은 전날 작업일의 뒤부터 읽고 계획 기간은 달력의 날짜로 센다`() {
                // given: 화요일 03시. 공장에서는 아직 월요일 작업일이다
                stubLines()

                // when
                facadeAt(LocalDateTime.of(2026, 11, 24, 3, 0)).plan()

                // then: 화요일이 다음 근무일로 잡히게 월요일의 뒤를 읽는다. 납기는 달력의 날짜라 11-24 부터 14일째다
                verify { workCalendarService.findWorkingDaysAfter(LocalDate.of(2026, 11, 23)) }
                verify { salesOrderService.findOpenLinesDueBy(LocalDate.of(2026, 12, 8)) }
            }

            @Test
            fun `준비되는 날이 납기보다 뒤면 그 차이만큼 늦는 것으로 담는다`() {
                // given: 납기가 사흘 전, 오늘, 나흘 뒤인 줄
                stubLines(
                    line(1, dueDate = LocalDate.of(2026, 11, 20)),
                    line(2, dueDate = LocalDate.of(2026, 11, 23)),
                    line(3, dueDate = NOV_27),
                )
                every { linePlanningFacade.plan(any(), any(), any()) } answers { readyOn(secondArg<LocalDateTime>().toLocalDate()) }

                // when
                val result = facadeAt(NOV_23_09).plan()

                // then: 납기일에 준비되면 늦은 것이 아니다. 일찍 준비돼도 음수가 되지 않는다
                assertThat(result.planned).extracting("lineNo", "lateDays").containsExactly(tuple(1L, 3L), tuple(2L, 0L), tuple(3L, 0L))
            }

            @Test
            fun `읽어 온 순서대로 계획한다`() {
                // given: 순서는 수주 서비스가 정해서 준다. 앞선 줄이 재고를 먼저 가져간다
                val first = line(5, dueDate = NOV_27)
                val second = line(2, dueDate = NOV_27)
                stubLines(first, second)
                every { linePlanningFacade.plan(any(), any(), any()) } answers { readyOn(secondArg<LocalDateTime>().toLocalDate()) }

                // when
                facadeAt(NOV_23_09).plan()

                // then
                verifyOrder {
                    linePlanningFacade.plan(first, any(), any())
                    linePlanningFacade.plan(second, any(), any())
                }
            }

            @Test
            fun `수주 줄을 계획하기 전마다 열쇠를 아직 쥐고 있는지 확인한다`() {
                // given
                stubLines(line(1, dueDate = NOV_27), line(2, dueDate = NOV_27))
                every { linePlanningFacade.plan(any(), any(), any()) } returns readyOn(NOV_23_09.toLocalDate())

                // when
                facadeAt(NOV_23_09).plan()

                // then: 시작할 때 한 번, 수주 줄마다 한 번
                verify(exactly = 3) { planningLockService.acquire() }
            }

            @Test
            fun `납기가 멀어 남겨 둔 수주 줄의 수를 결과에 담는다`() {
                // given
                stubLines()
                every { salesOrderService.countOpenLinesDueAfter(any()) } returns 3

                // when
                val result = facadeAt(NOV_23_09).plan()

                // then
                assertThat(result.leftOutCount).isEqualTo(3)
                assertThat(result.planned).isEmpty()
            }

            @Test
            fun `모자란 생산오더를 새 수주 줄보다 먼저 이어 붙인다`() {
                // given
                val line = line(1, dueDate = NOV_27)
                stubLines(line)
                every { schedulingFacade.findShortfalls(NOV_23_09) } returns listOf(SHORTFALL)
                every { shortfallPlanningFacade.append(any(), any(), any()) } just runs
                every { linePlanningFacade.plan(any(), any(), any()) } returns readyOn(NOV_27)

                // when
                val result = facadeAt(NOV_23_09).plan()

                // then: 붙인 것은 계획한 줄이 아니다. 카드의 "이어서 가는 작업지시"에 나온다
                verifyOrder {
                    shortfallPlanningFacade.append(SHORTFALL, NOV_23_09, WORKING_DAYS)
                    linePlanningFacade.plan(line, NOV_23_09, WORKING_DAYS)
                }
                assertThat(result.planned).extracting("lineNo").containsExactly(1L)
                assertThat(result.skipped).isEmpty()
                // 붙인 것만 있어도 카드를 띄우도록 결과에 남긴다(CNF-01)
                assertThat(result.appended).containsExactly(SHORTFALL)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `다른 계획이 실행 중이면 아무것도 읽지 않고 물러난다`() {
                // given
                every { planningLockService.acquire() } throws BusinessException(ALREADY_RUNNING)

                // when & then: 수주 줄을 읽기 전에 열쇠부터 잡는다
                assertThatThrownBy { facadeAt(NOV_23_09).plan() }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(ALREADY_RUNNING)
                verify(exactly = 0) { salesOrderService.findOpenLinesDueBy(any()) }
                verify(exactly = 0) { linePlanningFacade.plan(any(), any(), any()) }
            }

            @Test
            fun `도중에 열쇠를 잃으면 남은 수주 줄을 계획하지 않고 멈춘다`() {
                // given: 시작할 때는 잡았지만, 첫 수주 줄을 계획하려는 때에는 잠금을 쥔 연결이 끊겨 있다
                stubLines(line(1, dueDate = NOV_27), line(2, dueDate = NOV_27))
                every { planningLockService.acquire() } just runs andThenThrows IllegalStateException("연결이 끊겼다")

                // when & then: 열쇠 없이 계속하면 다른 계획과 같은 자리에 작업지시를 넣는다
                assertThatThrownBy { facadeAt(NOV_23_09).plan() }.isInstanceOf(IllegalStateException::class.java)
                verify(exactly = 0) { linePlanningFacade.plan(any(), any(), any()) }
            }

            @Test
            fun `계획할 수 없는 줄은 이유와 함께 건너뛴다`() {
                // given
                stubLines(line(1, dueDate = NOV_27))
                every { linePlanningFacade.plan(any(), any(), any()) } throws BusinessException(NO_USABLE_MOLD)

                // when
                val result = facadeAt(NOV_23_09).plan()

                // then
                assertThat(result.planned).isEmpty()
                assertThat(result.skipped)
                    .extracting("orderNo", "lineNo", "reason")
                    .containsExactly(tuple(ORDER_NO, 1L, NO_USABLE_MOLD))
            }

            @Test
            fun `건너뛴 줄이 있어도 그 뒤의 줄을 계획한다`() {
                // given: 첫 줄만 계획할 수 없다
                val first = line(1, dueDate = NOV_27)
                val second = line(2, dueDate = NOV_27)
                stubLines(first, second)
                every { linePlanningFacade.plan(first, any(), any()) } throws BusinessException(NO_USABLE_MOLD)
                every { linePlanningFacade.plan(second, any(), any()) } returns readyOn(NOV_23_09.toLocalDate())

                // when
                val result = facadeAt(NOV_23_09).plan()

                // then
                assertThat(result.skipped).extracting("lineNo").containsExactly(1L)
                assertThat(result.planned).extracting("lineNo").containsExactly(2L)
            }

            @Test
            fun `이어 붙일 수 없는 생산오더는 이유와 함께 건너뛰고 수주 줄은 계획한다`() {
                // given: 붙일 자리에 금형이 다른 설비에 잡혀 있다
                stubLines(line(2, dueDate = NOV_27))
                every { schedulingFacade.findShortfalls(any()) } returns listOf(SHORTFALL)
                every { shortfallPlanningFacade.append(any(), any(), any()) } throws BusinessException(MOLD_BOOKED_ON_OTHER_EQUIPMENT)
                every { linePlanningFacade.plan(any(), any(), any()) } returns readyOn(NOV_27)

                // when
                val result = facadeAt(NOV_23_09).plan()

                // then
                assertThat(result.skipped).extracting("orderNo", "lineNo", "reason")
                    .containsExactly(tuple("SO-20261119-000009", 3L, MOLD_BOOKED_ON_OTHER_EQUIPMENT))
                assertThat(result.appended).isEmpty()
                assertThat(result.planned).extracting("lineNo").containsExactly(2L)
            }

            @Test
            fun `업무 오류가 아닌 오류는 삼키지 않고 그대로 올린다`() {
                // given: DB 가 죽은 것 같은 오류. 건너뛸 일이 아니라 계획 전체가 멈춰야 한다
                stubLines(line(1, dueDate = NOV_27), line(2, dueDate = NOV_27))
                every { linePlanningFacade.plan(any(), any(), any()) } throws IllegalStateException("DB 연결이 끊겼다")

                // when & then
                assertThatThrownBy { facadeAt(NOV_23_09).plan() }.isInstanceOf(IllegalStateException::class.java)
                verify(exactly = 1) { linePlanningFacade.plan(any(), any(), any()) }
            }
        }
    }

    private fun facadeAt(now: LocalDateTime) = PlanningFacade(
        linePlanningFacade,
        shortfallPlanningFacade,
        schedulingFacade,
        salesOrderService,
        workCalendarService,
        planningLockService,
        Clock.fixed(now.atZone(ClockConfig.ZONE).toInstant(), ClockConfig.ZONE),
        HORIZON_DAYS,
    )

    private fun stubLines(vararg lines: OpenSalesOrderLineDto) {
        every { workCalendarService.findWorkingDaysAfter(any()) } returns WORKING_DAYS
        every { salesOrderService.findOpenLinesDueBy(any()) } returns lines.toList()
        every { salesOrderService.countOpenLinesDueAfter(any()) } returns 0
    }

    private fun line(
        salesOrderLineId: Long,
        dueDate: LocalDate,
    ) = OpenSalesOrderLineDto(salesOrderLineId, ORDER_NO, lineNo = salesOrderLineId, itemId = 10, itemCode = "F-LH", orderQty = 100, dueDate = dueDate)

    // 재고에서 잡은 것 없이 그날 준비된다
    private fun readyOn(readyDate: LocalDate) = LinePlanDto(readyDate, reservedQty = 0)

    companion object {
        private const val HORIZON_DAYS = 14L
        private const val ORDER_NO = "SO-20261120-000001"
        private val NOV_23_09: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
        private val NOV_27: LocalDate = LocalDate.of(2026, 11, 27)
        private val WORKING_DAYS = WorkingDays(listOf(LocalDate.of(2026, 11, 24)))
        private val SHORTFALL = ShortfallDto(12, "SO-20261119-000009", 3, 3, 1, 2, BigDecimal("45"), 8)
    }
}
