package com.minierp.core.mcp.change.tool

import com.minierp.core.change.domain.ChangeRequest
import com.minierp.core.change.domain.ChangeRequestStatus
import com.minierp.core.change.dto.internal.ChangeExecutionDto
import com.minierp.core.change.exception.ChangeRequestErrorCode.CHANGE_REQUEST_FAILED
import com.minierp.core.change.exception.ChangeRequestErrorCode.CHANGE_REQUEST_NOT_APPROVED
import com.minierp.core.change.facade.ChangeExecutionFacade
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.mcp.support.ToolCallException
import com.minierp.core.mes.workorder.dto.internal.WorkOrderChangePreviewDto
import com.minierp.core.mes.workorder.dto.internal.WorkOrderPlaceDto
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ChangeToolsUnitTest {

    private val changeExecutionFacade = mockk<ChangeExecutionFacade>()
    private val changeTools = ChangeTools(changeExecutionFacade)

    @Nested
    @DisplayName("executeChange - 승인된 변경안을 실행한다")
    inner class ExecuteChange {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `실행됨이면 변경안 번호와 상태와 옮긴 자리를 돌려준다`() {
                // given
                every { changeExecutionFacade.execute(ID) } returns ChangeExecutionDto(changeRequest(ChangeRequestStatus.EXECUTED, null), PREVIEW)

                // when
                val response = changeTools.executeChange(ID)

                // then
                assertThat(response.changeRequestId).isEqualTo(ID)
                assertThat(response.status).isEqualTo(ChangeRequestStatus.EXECUTED)
                assertThat(response.workOrderNo).isEqualTo("B")
                assertThat(response.from.equipmentCode).isEqualTo("eq03")
                assertThat(response.to.equipmentCode).isEqualTo("eq05")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `실행 실패면 남긴 변경안 번호와 까닭을 담은 CHANGE_REQUEST_FAILED 를 낸다`() {
                // given: APV-11. 실패한 상태는 커밋돼야 하므로 남길 변경안을 오류에 싣는다
                every { changeExecutionFacade.execute(ID) } returns ChangeExecutionDto(changeRequest(ChangeRequestStatus.FAILED, "자리가 바뀜"), PREVIEW)

                // when & then
                assertThatThrownBy { changeTools.executeChange(ID) }
                    .isInstanceOfSatisfying(ToolCallException::class.java) {
                        assertThat(it.errorCode).isEqualTo(CHANGE_REQUEST_FAILED)
                        assertThat(it.keptChangeRequestId).isEqualTo(ID)
                        assertThat(it.message).isEqualTo("CHANGE_REQUEST_FAILED: 변경안을 실행하지 못했습니다 ($ID, 자리가 바뀜)")
                    }
            }

            @Test
            fun `승인되지 않았으면 남길 것 없이 도구의 오류로 알린다`() {
                // given: APV-06-1
                every { changeExecutionFacade.execute(ID) } throws BusinessException(CHANGE_REQUEST_NOT_APPROVED, listOf("$ID: PROPOSED"))

                // when & then
                assertThatThrownBy { changeTools.executeChange(ID) }
                    .isInstanceOfSatisfying(ToolCallException::class.java) {
                        assertThat(it.errorCode).isEqualTo(CHANGE_REQUEST_NOT_APPROVED)
                        assertThat(it.keptChangeRequestId).isNull()
                    }
            }
        }
    }

    private fun changeRequest(
        status: ChangeRequestStatus,
        failureReason: String?,
    ) = ChangeRequest(
        ID, 100, status, 5, DAY, 3, DAY, DAY.atTime(8, 0), DAY.atTime(11, 20), DAY.atTime(19, 0), DAY.atTime(23, 10),
        "{}", "eq03 고장", 42, NOW, 42, NOW, NOW, failureReason,
    )

    companion object {
        private const val ID = 7L
        private val DAY: LocalDate = LocalDate.of(2026, 11, 24)
        private val NOW: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
        private val PREVIEW = WorkOrderChangePreviewDto(
            workOrderId = 100,
            workOrderNo = "B",
            from = WorkOrderPlaceDto(3, "eq03", DAY, DAY.atTime(8, 0), DAY.atTime(11, 20)),
            to = WorkOrderPlaceDto(5, "eq05", DAY, DAY.atTime(19, 0), DAY.atTime(23, 10)),
            needsSetup = false,
            waitingAssemblies = emptyList(),
            setupAddedWorkOrders = emptyList(),
            orderNo = "SO-1",
            lineNo = 1,
            dueDate = LocalDate.of(2026, 11, 27),
            dueAtRisk = false,
        )
    }
}
