package com.minierp.core.flow.facade

import com.minierp.core.erp.planning.dto.internal.NewProductionOrderDto
import com.minierp.core.erp.planning.exception.PlanningErrorCode.NO_SINGLE_SEMI_IN_BOM
import com.minierp.core.erp.planning.service.ProductionOrderService
import com.minierp.core.erp.salesorder.dto.internal.OpenSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.stock.service.StockService
import com.minierp.core.flow.dto.internal.LinePlanDto
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.domain.WorkingDays
import com.minierp.core.master.dto.internal.MoldEquipmentOptionDto
import com.minierp.core.master.dto.internal.SemiComponentDto
import com.minierp.core.master.service.BomService
import com.minierp.core.master.service.MoldService
import com.minierp.core.mes.scheduling.exception.SchedulingErrorCode.NO_EQUIPMENT_FOR_MOLD
import com.minierp.core.mes.scheduling.exception.SchedulingErrorCode.NO_SLOT_IN_WORK_CALENDAR
import com.minierp.core.mes.scheduling.exception.SchedulingErrorCode.NO_USABLE_MOLD
import com.minierp.core.mes.scheduling.facade.SchedulingFacade
import com.minierp.core.mes.workorder.dto.internal.LastWorkOnEquipmentDto
import com.minierp.core.mes.workorder.dto.internal.NewWorkOrderDto
import com.minierp.core.mes.workorder.service.WorkOrderService
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import io.mockk.verifyOrder
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 수주 줄 하나를 계획하는 흐름을 서비스 없이 확인한다. 스프링도 DB도 띄우지 않는다.
 * MES 의 SchedulingFacade 는 목으로 바꾸지 않고 목 서비스를 넣어 진짜로 만든다. ERP 와 MES 를 번갈아 부른 결과를 숫자로 보기 위해서다.
 * 완제품(품목 10) 1개에 성형품(품목 20) 1개가 든다. 금형 M-01 은 2칸에 수율 98%, eq03 에서 45초다. 받침대 J-01 은 as01 에서 30초다.
 * 정말로 동작하는지는 입구의 통합 테스트(PlanningFacadeTest)가 본다.
 */
class LinePlanningFacadeUnitTest {

    private val salesOrderService = mockk<SalesOrderService>()
    private val stockService = mockk<StockService>()
    private val bomService = mockk<BomService>()
    private val moldService = mockk<MoldService>()
    private val workOrderService = mockk<WorkOrderService>()
    private val productionOrderService = mockk<ProductionOrderService>()
    private val linePlanningFacade = LinePlanningFacade(
        SchedulingFacade(moldService, workOrderService, mockk(), SETUP_MINUTES),
        salesOrderService,
        stockService,
        bomService,
        productionOrderService,
    )

    @BeforeEach
    fun `재고도 잡힌 작업도 없는 공장을 준비한다`() {
        every { salesOrderService.markPlanned(any()) } just runs
        every { stockService.reserveUpTo(any(), any(), any(), any()) } returns 0
        every { bomService.findSemiComponents(FINISHED) } returns listOf(SemiComponentDto(SEMI, BigDecimal.ONE))
        every { moldService.findOptions(FINISHED) } returns listOf(JIG_ON_AS01)
        every { moldService.findOptions(SEMI) } returns listOf(MOLD_ON_EQ03)
        every { workOrderService.findLastOnEquipment(any()) } returns null
        every { workOrderService.findMoldFreeAt(any()) } returns null
        every { workOrderService.create(any()) } just runs
        every { productionOrderService.create(match { it.itemId == FINISHED }, any()) } returns ASSEMBLY_PO
        every { productionOrderService.create(match { it.itemId == SEMI }, any()) } returns MOLDING_PO
    }

    @Nested
    @DisplayName("plan - 수주 줄 하나를 계획한다")
    inner class Plan {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `완제품 재고로 전부 채워지면 만들 것 없이 PLANNED 로 바꾸고 계획한 날과 예약한 수량을 돌려준다`() {
                // given
                every { stockService.reserveUpTo(LINE_ID, FINISHED, 100, NOW) } returns 100

                // when
                val result = linePlanningFacade.plan(LINE, NOW, WORKING_DAYS)

                // then: 금형과 BOM 을 보지도 않는다
                assertThat(result).isEqualTo(LinePlanDto(day(23), reservedQty = 100))
                verify { salesOrderService.markPlanned(LINE_ID) }
                verify(exactly = 0) { bomService.findSemiComponents(any()) }
                verify(exactly = 0) { productionOrderService.create(any(), any()) }
                verify(exactly = 0) { workOrderService.create(any()) }
            }

            @Test
            fun `재고가 없으면 조립과 사출의 생산오더와 작업지시를 만들고 준비되는 날을 돌려준다`() {
                // given: 재고도 잡힌 작업도 없다

                // when
                val result = linePlanningFacade.plan(LINE, NOW, WORKING_DAYS)

                // then: 조립의 생산오더를 먼저 만들어야 사출의 것이 그것을 가리킬 수 있다
                verifyOrder {
                    productionOrderService.create(NewProductionOrderDto(LINE_ID, null, FINISHED, 100, 100, DUE_DATE), day(23))
                    productionOrderService.create(NewProductionOrderDto(LINE_ID, ASSEMBLY_PO, SEMI, 100, 104, DUE_DATE), day(23))
                }
                // 사출은 다음 근무일의 06시에 셋업부터, 조립은 사출이 끝난 다음 근무일의 06시부터다
                verify {
                    workOrderService.create(listOf(NewWorkOrderDto(MOLDING_PO, EQ03, M01, day(24), at(24, 6, 0), at(24, 7, 39), 104)))
                    workOrderService.create(listOf(NewWorkOrderDto(ASSEMBLY_PO, AS01, J01, day(25), at(25, 6, 0), at(25, 7, 50), 100)))
                }
                verify { salesOrderService.markPlanned(LINE_ID) }
                // 수요일 작업일에 조립이 끝나 목요일에 준비된다
                assertThat(result).isEqualTo(LinePlanDto(day(26), reservedQty = 0))
            }

            @Test
            fun `새벽에 계획하면 그날 06시부터 만든다`() {
                // given: 화요일 03시. 공장에서는 아직 월요일 작업일이다
                val tuesdayDawn = LocalDateTime.of(2026, 11, 24, 3, 0)

                // when
                val result = linePlanningFacade.plan(LINE, tuesdayDawn, WORKING_DAYS)

                // then: 3시간 뒤에 시작하는 화요일 작업일을 비우지 않는다. 생산오더 번호의 날짜는 달력의 날짜다
                verify { productionOrderService.create(any(), day(24)) }
                verify { workOrderService.create(listOf(NewWorkOrderDto(MOLDING_PO, EQ03, M01, day(24), at(24, 6, 0), at(24, 7, 39), 104))) }
                assertThat(result.readyDate).isEqualTo(day(26))
            }

            @Test
            fun `완제품 재고가 모자라면 남은 만큼만 만든다`() {
                // given: 30개를 재고에서 잡았다
                every { stockService.reserveUpTo(LINE_ID, FINISHED, 100, NOW) } returns 30

                // when
                val result = linePlanningFacade.plan(LINE, NOW, WORKING_DAYS)

                // then: 70 ÷ 0.98 = 71.4 → 72개
                assertThat(result.reservedQty).isEqualTo(30)
                verify { stockService.reserveUpTo(LINE_ID, SEMI, 70, NOW) }
                verify { productionOrderService.create(NewProductionOrderDto(LINE_ID, null, FINISHED, 70, 70, DUE_DATE), any()) }
                verify { productionOrderService.create(NewProductionOrderDto(LINE_ID, ASSEMBLY_PO, SEMI, 70, 72, DUE_DATE), any()) }
            }

            @Test
            fun `성형품 재고로 전부 채워지면 사출 없이 조립만 하고 조립은 다음 근무일부터다`() {
                // given
                every { stockService.reserveUpTo(LINE_ID, SEMI, 100, NOW) } returns 100

                // when
                val result = linePlanningFacade.plan(LINE, NOW, WORKING_DAYS)

                // then: 사출의 금형을 보지도 않는다. 성형품의 예약은 완제품의 예약 수량에 넣지 않는다
                verify(exactly = 0) { moldService.findOptions(SEMI) }
                verify(exactly = 1) { productionOrderService.create(any(), any()) }
                verify { workOrderService.create(listOf(NewWorkOrderDto(ASSEMBLY_PO, AS01, J01, day(24), at(24, 6, 0), at(24, 7, 50), 100))) }
                assertThat(result).isEqualTo(LinePlanDto(day(25), reservedQty = 0))
            }

            @Test
            fun `조립의 지시 수량만큼 성형품이 필요하다`() {
                // given: 받침대의 수율이 99% 고, 완제품 1개에 성형품이 2개 든다
                every { moldService.findOptions(FINISHED) } returns listOf(JIG_ON_AS01.copy(expectedYield = BigDecimal("0.99")))
                every { bomService.findSemiComponents(FINISHED) } returns listOf(SemiComponentDto(SEMI, BigDecimal(2)))

                // when
                linePlanningFacade.plan(LINE, NOW, WORKING_DAYS)

                // then: 조립은 102개를 지시하고 성형품은 204개가 필요하다. 204 ÷ 0.98 = 208.2 → 209 → 210개
                verify { productionOrderService.create(NewProductionOrderDto(LINE_ID, null, FINISHED, 100, 102, DUE_DATE), any()) }
                verify { stockService.reserveUpTo(LINE_ID, SEMI, 204, NOW) }
                verify { productionOrderService.create(NewProductionOrderDto(LINE_ID, ASSEMBLY_PO, SEMI, 204, 210, DUE_DATE), any()) }
            }

            @Test
            fun `설비에 같은 금형이 올라가 있으면 그 작업이 끝나는 때에 셋업 없이 시작한다`() {
                // given: eq03 의 마지막 작업이 M-01 로 07:39 에 끝난다
                every { workOrderService.findLastOnEquipment(EQ03) } returns LastWorkOnEquipmentDto(M01, at(24, 7, 39))
                every { workOrderService.findMoldFreeAt(M01) } returns at(24, 7, 39)

                // when
                linePlanningFacade.plan(LINE, NOW, WORKING_DAYS)

                // then: 52사이클, 39분이다
                verify { workOrderService.create(listOf(NewWorkOrderDto(MOLDING_PO, EQ03, M01, day(24), at(24, 7, 39), at(24, 8, 18), 104))) }
            }

            @Test
            fun `금형이 그 뒤에 다른 설비로 옮겨 갔으면 다시 셋업한다`() {
                // given: eq03 의 마지막 작업은 M-01 이었지만, 금형은 그 뒤에 다른 설비에서 10시까지 쓰인다
                every { workOrderService.findLastOnEquipment(EQ03) } returns LastWorkOnEquipmentDto(M01, at(24, 7, 39))
                every { workOrderService.findMoldFreeAt(M01) } returns at(24, 10, 0)

                // when
                linePlanningFacade.plan(LINE, NOW, WORKING_DAYS)

                // then: 금형이 풀리는 10시에 셋업부터 한다
                verify { workOrderService.create(listOf(NewWorkOrderDto(MOLDING_PO, EQ03, M01, day(24), at(24, 10, 0), at(24, 11, 39), 104))) }
            }

            @Test
            fun `가장 일찍 시작할 수 있는 금형과 설비를 고른다`() {
                // given: M-01 은 eq03 과 eq05 에 올릴 수 있고, eq03 은 다른 금형으로 수요일 새벽까지 잡혀 있다
                every { moldService.findOptions(SEMI) } returns listOf(MOLD_ON_EQ03, MOLD_ON_EQ03.copy(equipmentId = EQ05, equipmentCode = "eq05"))
                every { workOrderService.findLastOnEquipment(EQ03) } returns LastWorkOnEquipmentDto(moldId = 9, plannedEndAt = at(25, 2, 8))

                // when
                linePlanningFacade.plan(LINE, NOW, WORKING_DAYS)

                // then
                verify { workOrderService.create(listOf(NewWorkOrderDto(MOLDING_PO, EQ05, M01, day(24), at(24, 6, 0), at(24, 7, 39), 104))) }
            }

            @Test
            fun `조립기가 그 뒤까지 잡혀 있으면 조립기가 비는 때부터 조립한다`() {
                // given: as01 이 다른 받침대로 목요일 12시까지 잡혀 있다. 사출은 화요일에 끝난다
                every { workOrderService.findLastOnEquipment(AS01) } returns LastWorkOnEquipmentDto(moldId = 99, plannedEndAt = at(26, 12, 0))

                // when
                val result = linePlanningFacade.plan(LINE, NOW, WORKING_DAYS)

                // then
                verify { workOrderService.create(listOf(NewWorkOrderDto(ASSEMBLY_PO, AS01, J01, day(26), at(26, 12, 0), at(26, 13, 50), 100))) }
                assertThat(result.readyDate).isEqualTo(day(27))
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `BOM 에 성형품이 없으면 계획할 수 없다고 알린다`() {
                // given
                every { bomService.findSemiComponents(FINISHED) } returns emptyList()

                // when & then
                assertPlanFailsWith(NO_SINGLE_SEMI_IN_BOM)
            }

            @Test
            fun `BOM 에 성형품이 둘 이상이면 계획할 수 없다고 알린다`() {
                // given: 이 계획은 완제품 하나에 성형품 한 가지가 든다고 본다
                every { bomService.findSemiComponents(FINISHED) } returns listOf(SemiComponentDto(SEMI, BigDecimal.ONE), SemiComponentDto(21, BigDecimal.ONE))

                // when & then
                assertPlanFailsWith(NO_SINGLE_SEMI_IN_BOM)
            }

            @Test
            fun `쓸 수 있는 금형이 없으면 계획할 수 없다고 알린다`() {
                // given: 금형이 없거나 모두 정비 중이다
                every { moldService.findOptions(SEMI) } returns emptyList()
                every { moldService.countAvailable(SEMI) } returns 0

                // when & then
                assertPlanFailsWith(NO_USABLE_MOLD)
            }

            @Test
            fun `조립의 받침대가 없으면 계획할 수 없다고 알린다`() {
                // given
                every { moldService.findOptions(FINISHED) } returns emptyList()
                every { moldService.countAvailable(FINISHED) } returns 0

                // when & then
                assertPlanFailsWith(NO_USABLE_MOLD)
            }

            @Test
            fun `금형은 있지만 올릴 설비가 없으면 계획할 수 없다고 알린다`() {
                // given
                every { moldService.findOptions(SEMI) } returns emptyList()
                every { moldService.countAvailable(SEMI) } returns 1

                // when & then
                assertPlanFailsWith(NO_EQUIPMENT_FOR_MOLD)
            }

            @Test
            fun `달력에 다음 근무일이 없으면 계획할 수 없다고 알린다`() {
                // given: 근무 달력이 계획한 날에서 끝난다

                // when & then
                assertThatThrownBy { linePlanningFacade.plan(LINE, NOW, WorkingDays(emptyList())) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(NO_SLOT_IN_WORK_CALENDAR)
            }

            @Test
            fun `사출이 끝난 뒤에 조립할 근무일이 없으면 계획할 수 없다고 알린다`() {
                // given: 근무일이 화요일 하루뿐이다

                // when & then
                assertThatThrownBy { linePlanningFacade.plan(LINE, NOW, WorkingDays(listOf(day(24)))) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(NO_SLOT_IN_WORK_CALENDAR)
                verify(exactly = 0) { salesOrderService.markPlanned(any()) }
            }

            private fun assertPlanFailsWith(expected: Any) {
                assertThatThrownBy { linePlanningFacade.plan(LINE, NOW, WORKING_DAYS) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(expected)
                // 줄을 PLANNED 로 바꾸지 않는다. 앞에서 잡은 것은 트랜잭션이 되돌린다
                verify(exactly = 0) { salesOrderService.markPlanned(any()) }
            }
        }
    }

    companion object {
        private const val SETUP_MINUTES = 60L
        private const val LINE_ID = 7L
        private const val FINISHED = 10L
        private const val SEMI = 20L
        private const val ASSEMBLY_PO = 11L
        private const val MOLDING_PO = 12L
        private const val M01 = 1L
        private const val J01 = 91L
        private const val EQ03 = 3L
        private const val EQ05 = 5L
        private const val AS01 = 81L

        // 계획하는 날은 2026-11-23 월요일이다
        private val NOW: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
        private val DUE_DATE: LocalDate = LocalDate.of(2026, 11, 27)
        private val WORKING_DAYS = WorkingDays(listOf(day(24), day(25), day(26), day(27), day(30)))
        private val LINE = OpenSalesOrderLineDto(LINE_ID, "SO-20261120-000001", lineNo = 1, itemId = FINISHED, itemCode = "F-LH", orderQty = 100, dueDate = DUE_DATE)
        private val MOLD_ON_EQ03 = MoldEquipmentOptionDto(M01, "M-01", EQ03, "eq03", cavityCount = 2, BigDecimal("0.98"), BigDecimal("45"))
        private val JIG_ON_AS01 = MoldEquipmentOptionDto(J01, "J-01", AS01, "as01", cavityCount = 1, BigDecimal.ONE, BigDecimal("30"))

        private fun day(dayOfMonth: Int): LocalDate = LocalDate.of(2026, 11, dayOfMonth)

        private fun at(
            dayOfMonth: Int,
            hour: Int,
            minute: Int,
        ): LocalDateTime = LocalDateTime.of(2026, 11, dayOfMonth, hour, minute)
    }
}
