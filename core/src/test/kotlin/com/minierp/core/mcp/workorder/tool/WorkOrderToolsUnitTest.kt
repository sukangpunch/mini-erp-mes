package com.minierp.core.mcp.workorder.tool

import com.minierp.core.master.service.EquipmentService
import com.minierp.core.mcp.support.ToolCallException
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.dto.internal.WorkOrderProgressDto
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
    private val equipmentService = mockk<EquipmentService>()
    private val workOrderTools = WorkOrderTools(workOrderService, equipmentService)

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

    private fun row(workOrderNo: String) = WorkOrderProgressDto(
        workOrderNo, "eq03", "M-01", "S-LH", 104, DAY.atTime(6, 0), DAY.atTime(12, 0), WorkOrderStatus.RUNNING, 20, 40, 3, 37,
    )

    companion object {
        private val DAY: LocalDate = LocalDate.of(2026, 11, 24)
    }
}
