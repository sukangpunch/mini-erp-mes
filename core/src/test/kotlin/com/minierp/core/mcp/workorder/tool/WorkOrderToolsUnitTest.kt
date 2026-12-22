package com.minierp.core.mcp.workorder.tool

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.mcp.support.ToolCallException
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.dto.internal.SetupAddedDto
import com.minierp.core.mes.workorder.dto.internal.WaitingAssemblyDto
import com.minierp.core.mes.workorder.dto.internal.WorkOrderChangePreviewDto
import com.minierp.core.mes.workorder.dto.internal.WorkOrderPlaceDto
import com.minierp.core.mes.workorder.dto.internal.WorkOrderProgressDto
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.NOT_CHANGEABLE
import com.minierp.core.mes.workorder.service.WorkOrderChangeService
import com.minierp.core.mes.workorder.service.WorkOrderService
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** 작업지시 도구가 MES 의 결과를 에이전트에게 줄 모양으로 바꾸는지를 서비스 없이 확인한다. MCP 로 정말 불리는지는 WorkOrderToolsTest 가 본다. */
class WorkOrderToolsUnitTest {

    private val workOrderService = mockk<WorkOrderService>()
    private val workOrderChangeService = mockk<WorkOrderChangeService>()
    private val equipmentService = mockk<EquipmentService>()
    private val workOrderTools = WorkOrderTools(workOrderService, workOrderChangeService, equipmentService)

    @Nested
    @DisplayName("listWorkOrders - 작업일 하나의 작업지시와 진척을 본다")
    inner class ListWorkOrders {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `설비를 주지 않으면 그 작업일의 모든 설비의 것을 읽는다`() {
                // given
                every { workOrderService.findProgressByWorkDate(DAY, null) } returns listOf(row("WO-1"))

                // when
                val response = workOrderTools.listWorkOrders("2026-11-24", null)

                // then
                assertThat(response.workDate).isEqualTo(DAY)
                assertThat(response.workOrders.single().goodQty).isEqualTo(37)
            }

            @Test
            fun `설비를 주면 코드를 번호로 바꿔 그 설비의 것만 읽는다`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns 3
                every { workOrderService.findProgressByWorkDate(DAY, 3) } returns listOf(row("WO-2"))

                // when & then
                assertThat(workOrderTools.listWorkOrders("2026-11-24", "eq03").workOrders.map { it.workOrderNo }).containsExactly("WO-2")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 설비면 EQUIPMENT_NOT_FOUND 에 설비 코드를 담고 작업지시를 읽지 않는다`() {
                // given
                every { equipmentService.findIdByCode("eq99") } returns null

                // when & then
                assertThatThrownBy { workOrderTools.listWorkOrders("2026-11-24", "eq99") }
                    .isInstanceOf(ToolCallException::class.java)
                    .hasMessage("EQUIPMENT_NOT_FOUND: 설비를 찾을 수 없습니다 (eq99)")
                verify(exactly = 0) { workOrderService.findProgressByWorkDate(any(), any()) }
            }
        }
    }

    @Nested
    @DisplayName("previewWorkOrderChange - 작업지시를 옮겼을 때의 자리와 영향을 계산한다")
    inner class PreviewWorkOrderChange {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `계산을 자리와 수주 줄과 기다리는 조립으로 묶어 돌려준다`() {
                // given
                every { workOrderChangeService.preview("WO-1", "eq05", DAY) } returns WorkOrderChangePreviewDto(
                    "WO-1",
                    WorkOrderPlaceDto("eq03", DAY, DAY.atTime(8, 0), DAY.atTime(11, 20)),
                    WorkOrderPlaceDto("eq05", DAY, DAY.atTime(19, 0), DAY.atTime(23, 10)),
                    needsSetup = false,
                    waitingAssemblies = listOf(WaitingAssemblyDto("WO-9", "as01", DAY)),
                    setupAddedWorkOrders = listOf(SetupAddedDto("WO-7", "eq03")),
                    orderNo = "SO-1",
                    lineNo = 1,
                    dueDate = LocalDate.of(2026, 11, 27),
                    dueAtRisk = false,
                )

                // when
                val response = workOrderTools.previewWorkOrderChange("WO-1", "eq05", "2026-11-24")

                // then
                assertThat(response.from.equipmentCode).isEqualTo("eq03")
                assertThat(response.to.endAt).isEqualTo(DAY.atTime(23, 10))
                assertThat(response.salesOrder.orderNo).isEqualTo("SO-1")
                assertThat(response.salesOrder.lineNo).isEqualTo(1)
                assertThat(response.waitingAssemblies.single().workOrderNo).isEqualTo("WO-9")
                assertThat(response.setupAddedWorkOrders.single().equipmentCode).isEqualTo("eq03")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `작업일의 모양이 틀리면 INVALID_REQUEST 이고 계산하지 않는다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertThatThrownBy { workOrderTools.previewWorkOrderChange("WO-1", "eq05", "내일") }
                    .isInstanceOf(ToolCallException::class.java)
                    .hasMessage("INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (toWorkDate 는 2026-12-04 모양이어야 합니다: 내일)")
                verify(exactly = 0) { workOrderChangeService.preview(any(), any(), any()) }
            }

            @Test
            fun `업무 오류는 오류 코드와 까닭을 담아 감싼다`() {
                // given
                every { workOrderChangeService.preview("WO-1", "eq05", DAY) } throws BusinessException(NOT_CHANGEABLE, listOf("WO-1: RUNNING"))

                // when & then
                assertThatThrownBy { workOrderTools.previewWorkOrderChange("WO-1", "eq05", "2026-11-24") }
                    .isInstanceOf(ToolCallException::class.java)
                    .hasMessage("WORK_ORDER_NOT_CHANGEABLE: 시작하지 않은 작업지시만 바꿀 수 있습니다 (WO-1: RUNNING)")
            }
        }
    }

    private fun row(workOrderNo: String) = WorkOrderProgressDto(
        workOrderNo, "eq03", "M-01", "S-LH", 104, DAY.atTime(6, 0), DAY.atTime(12, 0), WorkOrderStatus.RUNNING, 20, 40, 3, 37,
    )

    companion object {
        private val DAY: LocalDate = LocalDate.of(2026, 11, 24)
    }
}
