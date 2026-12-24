package com.minierp.core.mcp.workorder.tool

import com.minierp.core.change.domain.ChangeRequest
import com.minierp.core.change.domain.ChangeRequestStatus
import com.minierp.core.change.exception.ChangeRequestErrorCode.CHANGE_REQUEST_WAITING
import com.minierp.core.change.service.ChangeRequestService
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
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import java.time.LocalDate

/** 작업지시 도구가 MES 의 결과를 에이전트에게 줄 모양으로 바꾸는지를 서비스 없이 확인한다. MCP 로 정말 불리는지는 WorkOrderToolsTest 가 본다. */
class WorkOrderToolsUnitTest {

    private val workOrderService = mockk<WorkOrderService>()
    private val workOrderChangeService = mockk<WorkOrderChangeService>()
    private val equipmentService = mockk<EquipmentService>()
    private val changeRequestService = mockk<ChangeRequestService>()
    private val workOrderTools = WorkOrderTools(workOrderService, workOrderChangeService, equipmentService, changeRequestService)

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
                every { workOrderChangeService.preview("WO-1", "eq05", DAY) } returns PREVIEW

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

    @Nested
    @DisplayName("proposeWorkOrderChange - 미리보기를 다시 계산해 변경안으로 올린다")
    inner class ProposeWorkOrderChange {

        @BeforeEach
        fun `부른 사람을 JWT 로 둔다`() {
            val jwt = Jwt.withTokenValue("token").header("alg", "RS256").subject(CALLER_ID.toString()).build()
            SecurityContextHolder.getContext().authentication = JwtAuthenticationToken(jwt)
        }

        @AfterEach
        fun `부른 사람을 지운다`() {
            SecurityContextHolder.clearContext()
        }

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `다시 계산한 미리보기를 JWT 의 사용자가 올린 변경안으로 등록하고 번호와 상태와 미리보기를 돌려준다`() {
                // given
                every { workOrderChangeService.preview("WO-1", "eq05", DAY) } returns PREVIEW
                every { changeRequestService.propose(PREVIEW, "eq03 고장", CALLER_ID) } returns proposed()

                // when
                val response = workOrderTools.proposeWorkOrderChange("WO-1", "eq05", "2026-11-24", "eq03 고장")

                // then
                assertThat(response.changeRequestId).isEqualTo(7)
                assertThat(response.status).isEqualTo(ChangeRequestStatus.PROPOSED)
                assertThat(response.preview.to.startAt).isEqualTo(DAY.atTime(19, 0))
                assertThat(response.preview.salesOrder.orderNo).isEqualTo("SO-1")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `기다리는 변경안이 있으면 그 번호를 담은 CHANGE_REQUEST_WAITING 으로 감싼다`() {
                // given: APV-09-1
                every { workOrderChangeService.preview("WO-1", "eq05", DAY) } returns PREVIEW
                every { changeRequestService.propose(PREVIEW, "eq03 고장", CALLER_ID) } throws BusinessException(CHANGE_REQUEST_WAITING, listOf("6"))

                // when & then
                assertThatThrownBy { workOrderTools.proposeWorkOrderChange("WO-1", "eq05", "2026-11-24", "eq03 고장") }
                    .isInstanceOf(ToolCallException::class.java)
                    .hasMessage("CHANGE_REQUEST_WAITING: 승인이나 실행을 기다리는 변경안이 있습니다 (6)")
            }

            @Test
            fun `미리보기가 받지 않는 변경이면 그 오류로 감싸고 등록하지 않는다`() {
                // given
                every { workOrderChangeService.preview("WO-1", "eq05", DAY) } throws BusinessException(NOT_CHANGEABLE, listOf("WO-1: RUNNING"))

                // when & then
                assertThatThrownBy { workOrderTools.proposeWorkOrderChange("WO-1", "eq05", "2026-11-24", "eq03 고장") }
                    .isInstanceOf(ToolCallException::class.java)
                    .hasMessage("WORK_ORDER_NOT_CHANGEABLE: 시작하지 않은 작업지시만 바꿀 수 있습니다 (WO-1: RUNNING)")
                verify(exactly = 0) { changeRequestService.propose(any(), any(), any()) }
            }
        }
    }

    private fun row(workOrderNo: String) = WorkOrderProgressDto(
        workOrderNo, "eq03", "M-01", "S-LH", 104, DAY.atTime(6, 0), DAY.atTime(12, 0), WorkOrderStatus.RUNNING, 20, 40, 3, 37,
    )

    private fun proposed() = ChangeRequest(
        changeRequestId = 7,
        workOrderId = 100,
        status = ChangeRequestStatus.PROPOSED,
        toEquipmentId = 5,
        toWorkDate = DAY,
        fromEquipmentId = 3,
        fromWorkDate = DAY,
        fromStartAt = DAY.atTime(8, 0),
        fromEndAt = DAY.atTime(11, 20),
        previewStartAt = DAY.atTime(19, 0),
        previewEndAt = DAY.atTime(23, 10),
        previewJson = "{}",
        reason = "eq03 고장",
        proposedBy = CALLER_ID,
        proposedAt = DAY.atTime(9, 0),
        decidedBy = null,
        decidedAt = null,
        executedAt = null,
        failureReason = null,
    )

    companion object {
        private val DAY: LocalDate = LocalDate.of(2026, 11, 24)
        private const val CALLER_ID = 42L

        private val PREVIEW = WorkOrderChangePreviewDto(
            workOrderId = 100,
            workOrderNo = "WO-1",
            from = WorkOrderPlaceDto(3, "eq03", DAY, DAY.atTime(8, 0), DAY.atTime(11, 20)),
            to = WorkOrderPlaceDto(5, "eq05", DAY, DAY.atTime(19, 0), DAY.atTime(23, 10)),
            needsSetup = false,
            waitingAssemblies = listOf(WaitingAssemblyDto("WO-9", "as01", DAY)),
            setupAddedWorkOrders = listOf(SetupAddedDto("WO-7", "eq03")),
            orderNo = "SO-1",
            lineNo = 1,
            dueDate = LocalDate.of(2026, 11, 27),
            dueAtRisk = false,
        )
    }
}
