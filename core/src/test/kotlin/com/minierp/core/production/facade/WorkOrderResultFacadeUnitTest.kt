package com.minierp.core.production.facade

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.service.MoldService
import com.minierp.core.planning.service.ProductionOrderService
import com.minierp.core.production.dto.internal.ShiftCycleCountDto
import com.minierp.core.production.dto.internal.ShiftResultDto
import com.minierp.core.production.service.CycleLogService
import com.minierp.core.production.service.ProductionResultService
import com.minierp.core.quality.dto.internal.ShiftDefectQtyDto
import com.minierp.core.quality.service.DefectRecordService
import com.minierp.core.workorder.domain.WorkOrder
import com.minierp.core.workorder.domain.WorkOrderStatus
import com.minierp.core.workorder.exception.WorkOrderErrorCode.WORK_ORDER_NOT_FOUND
import com.minierp.core.workorder.service.WorkOrderService
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import io.mockk.verifyOrder
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 작업지시 하나의 실적을 다시 계산하는 흐름을 서비스 없이 확인한다. 스프링도 DB도 띄우지 않는다.
 * 작업지시 41 은 11-24 화요일의 사출(금형 1, 2칸, 104개)이고 생산오더 12 의 것이다. 주간은 1번 교대다.
 * 정말로 동작하는지는 입구의 통합 테스트(ProductionResultFacadeTest)가 본다.
 */
class WorkOrderResultFacadeUnitTest {

    private val workOrderService = mockk<WorkOrderService>()
    private val cycleLogService = mockk<CycleLogService>()
    private val productionResultService = mockk<ProductionResultService>()
    private val defectRecordService = mockk<DefectRecordService>()
    private val productionOrderService = mockk<ProductionOrderService>()
    private val moldService = mockk<MoldService>()
    private val workOrderResultFacade = WorkOrderResultFacade(
        workOrderService,
        cycleLogService,
        productionResultService,
        defectRecordService,
        productionOrderService,
        moldService,
    )

    @BeforeEach
    fun `설비에 내려간 작업지시 하나를 준비한다`() {
        every { workOrderService.lock(WORK_ORDER_ID) } returns workOrder(WorkOrderStatus.RELEASED)
        every { workOrderService.markRunning(any()) } just runs
        every { moldService.findCavityCount(MOLD_ID) } returns 2
        every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns emptyList()
        every { defectRecordService.findDefectQtyByShift(WORK_ORDER_ID, WORK_DATE) } returns emptyList()
        every { productionResultService.save(any(), any()) } just runs
        every { productionOrderService.markInProgress(any()) } just runs
    }

    @Nested
    @DisplayName("recalculate - 작업지시 하나의 실적을 다시 계산한다")
    inner class Recalculate {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `작업지시를 잠근 뒤에 세고, 계산한 실적을 저장한다`() {
                // given: 30번 찍었고 불량이 2개다
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 30, AT_0722))
                every { defectRecordService.findDefectQtyByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftDefectQtyDto(DAY, 2))

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0722)

                // then: 잠그기 전에 세면 같은 작업지시를 동시에 다시 계산하는 다른 쪽과 엇갈린다
                verifyOrder {
                    workOrderService.lock(WORK_ORDER_ID)
                    cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE)
                    productionResultService.save(WORK_ORDER_ID, listOf(ShiftResultDto(DAY, 30, 60, 2, 58)))
                }
            }

            @Test
            fun `설비에 내려간 작업지시에 사이클이 세어지면 도는 중으로, 그 생산오더를 진행 중으로 바꾼다`() {
                // given
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 1, AT_0722))

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0722)

                // then
                verify { workOrderService.markRunning(WORK_ORDER_ID) }
                verify { productionOrderService.markInProgress(PRODUCTION_ORDER_ID) }
            }

            @Test
            fun `이미 도는 중인 작업지시는 상태를 다시 바꾸지 않는다`() {
                // given
                every { workOrderService.lock(WORK_ORDER_ID) } returns workOrder(WorkOrderStatus.RUNNING)
                every { cycleLogService.countByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftCycleCountDto(DAY, 40, AT_0722))

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0722)

                // then: 실적은 고치고 상태는 그대로 둔다
                verify { productionResultService.save(WORK_ORDER_ID, listOf(ShiftResultDto(DAY, 40, 80, 0, 80))) }
                verify(exactly = 0) { workOrderService.markRunning(any()) }
                verify(exactly = 0) { productionOrderService.markInProgress(any()) }
            }

            @Test
            fun `사이클이 없으면 실적도 상태도 건드리지 않는다`() {
                // given: 불량 기록만 먼저 들어왔다
                every { defectRecordService.findDefectQtyByShift(WORK_ORDER_ID, WORK_DATE) } returns listOf(ShiftDefectQtyDto(DAY, 2))

                // when
                workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0722)

                // then
                verify(exactly = 0) { productionResultService.save(any(), any()) }
                verify(exactly = 0) { workOrderService.markRunning(any()) }
                verify(exactly = 0) { productionOrderService.markInProgress(any()) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 작업지시면 아무것도 세지 않고 그 오류를 올린다`() {
                // given
                every { workOrderService.lock(WORK_ORDER_ID) } throws BusinessException(WORK_ORDER_NOT_FOUND)

                // when & then
                assertThatThrownBy { workOrderResultFacade.recalculate(WORK_ORDER_ID, AT_0722) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(WORK_ORDER_NOT_FOUND)
                verify(exactly = 0) { cycleLogService.countByShift(any(), any()) }
            }
        }
    }

    private fun workOrder(status: WorkOrderStatus) = WorkOrder(
        workOrderId = WORK_ORDER_ID,
        workOrderNo = "WO-20261124-000041",
        productionOrderId = PRODUCTION_ORDER_ID,
        equipmentId = 3,
        moldId = MOLD_ID,
        workDate = WORK_DATE,
        seqNo = 1,
        plannedQty = 104,
        plannedStartAt = LocalDateTime.of(2026, 11, 24, 6, 0),
        plannedEndAt = LocalDateTime.of(2026, 11, 24, 7, 39),
        status = status,
    )

    companion object {
        private const val WORK_ORDER_ID = 41L
        private const val PRODUCTION_ORDER_ID = 12L
        private const val MOLD_ID = 1L
        private const val DAY = 1L
        private val WORK_DATE: LocalDate = LocalDate.of(2026, 11, 24)
        private val AT_0722: LocalDateTime = LocalDateTime.of(2026, 11, 24, 7, 22)
    }
}
