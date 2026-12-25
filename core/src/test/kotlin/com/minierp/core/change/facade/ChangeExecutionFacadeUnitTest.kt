package com.minierp.core.change.facade

import com.minierp.core.change.domain.ChangeRequest
import com.minierp.core.change.domain.ChangeRequestStatus
import com.minierp.core.change.exception.ChangeRequestErrorCode.CHANGE_REQUEST_NOT_APPROVED
import com.minierp.core.change.service.ChangeRequestService
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.mes.workorder.dto.internal.WorkOrderChangePreviewDto
import com.minierp.core.mes.workorder.dto.internal.WorkOrderPlaceDto
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.NOT_CHANGEABLE
import com.minierp.core.mes.workorder.service.WorkOrderChangeService
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ChangeExecutionFacadeUnitTest {

    private val changeRequestService = mockk<ChangeRequestService>()
    private val workOrderChangeService = mockk<WorkOrderChangeService>()
    private val changeExecutionFacade = ChangeExecutionFacade(changeRequestService, workOrderChangeService)

    @BeforeEach
    fun `승인된 7번은 B 를 eq05 의 19시에 붙이는 것이다`() {
        every { changeRequestService.lockApproved(ID) } returns APPROVED
        every { changeRequestService.approvedPreviewOf(APPROVED) } returns PREVIEW
        every { changeRequestService.markExecuted(APPROVED) } returns APPROVED.copy(status = ChangeRequestStatus.EXECUTED, executedAt = NOW)
        every { changeRequestService.markFailed(APPROVED, any()) } answers {
            APPROVED.copy(status = ChangeRequestStatus.FAILED, executedAt = NOW, failureReason = secondArg())
        }
        every { workOrderChangeService.move(any()) } returns true
    }

    @Nested
    @DisplayName("execute - 승인된 변경안을 실행한다")
    inner class Execute {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `다시 계산한 미리보기가 승인 때와 같으면 작업지시를 옮기고 실행됨으로 끝낸다`() {
                // given: APV-01-1
                every { workOrderChangeService.preview("B", "eq05", DAY) } returns PREVIEW

                // when
                val result = changeExecutionFacade.execute(ID)

                // then
                assertThat(result.changeRequest.status).isEqualTo(ChangeRequestStatus.EXECUTED)
                assertThat(result.preview).isEqualTo(PREVIEW)
                verify(exactly = 1) { workOrderChangeService.move(PREVIEW) }
            }

            @Test
            fun `자리가 바뀌었으면 옮기지 않고 그 까닭으로 실행 실패로 끝낸다`() {
                // given: APV-03-1
                val later = PREVIEW.copy(to = PREVIEW.to.copy(startAt = DAY.atTime(20, 30), endAt = DAY.plusDays(1).atTime(0, 40)))
                every { workOrderChangeService.preview("B", "eq05", DAY) } returns later

                // when
                val result = changeExecutionFacade.execute(ID)

                // then
                assertThat(result.changeRequest.status).isEqualTo(ChangeRequestStatus.FAILED)
                assertThat(result.changeRequest.failureReason).isEqualTo(
                    "승인 때와 자리가 다릅니다: eq05 2026-11-24T19:00 ~ 2026-11-24T23:10 → eq05 2026-11-24T20:30 ~ 2026-11-25T00:40",
                )
                verify(exactly = 0) { workOrderChangeService.move(any()) }
            }

            @Test
            fun `미리보기와 옮기기 사이에 작업지시를 시작했으면 실행 실패로 끝낸다`() {
                // given: 늦게 온 사이클로 B 가 진행 중이 되어 옮길 줄이 없다
                every { workOrderChangeService.preview("B", "eq05", DAY) } returns PREVIEW
                every { workOrderChangeService.move(PREVIEW) } returns false

                // when
                val result = changeExecutionFacade.execute(ID)

                // then
                assertThat(result.changeRequest.status).isEqualTo(ChangeRequestStatus.FAILED)
                assertThat(result.changeRequest.failureReason).isEqualTo("WORK_ORDER_NOT_CHANGEABLE: 시작하지 않은 작업지시만 바꿀 수 있습니다 (B)")
            }

            @Test
            fun `다시 계산한 미리보기가 규칙에 걸리면 그 오류의 글로 실행 실패로 끝낸다`() {
                // given: 승인 뒤 B 를 찍기 시작했다(WOC-01)
                every { workOrderChangeService.preview("B", "eq05", DAY) } throws BusinessException(NOT_CHANGEABLE, listOf("B: RUNNING"))

                // when
                val result = changeExecutionFacade.execute(ID)

                // then
                assertThat(result.changeRequest.status).isEqualTo(ChangeRequestStatus.FAILED)
                assertThat(result.changeRequest.failureReason).isEqualTo("WORK_ORDER_NOT_CHANGEABLE: 시작하지 않은 작업지시만 바꿀 수 있습니다 (B: RUNNING)")
                verify(exactly = 0) { workOrderChangeService.move(any()) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `승인되지 않은 변경안이면 그 오류를 그대로 내고 미리보기도 하지 않는다`() {
                // given: APV-06-1
                every { changeRequestService.lockApproved(ID) } throws BusinessException(CHANGE_REQUEST_NOT_APPROVED, listOf("$ID: PROPOSED"))

                // when & then
                assertThatThrownBy { changeExecutionFacade.execute(ID) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(CHANGE_REQUEST_NOT_APPROVED)
                verify(exactly = 0) { workOrderChangeService.preview(any(), any(), any()) }
            }
        }
    }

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
        private val APPROVED = ChangeRequest(
            ID, 100, ChangeRequestStatus.APPROVED, 5, DAY, 3, DAY, DAY.atTime(8, 0), DAY.atTime(11, 20), DAY.atTime(19, 0), DAY.atTime(23, 10),
            "{}", "eq03 고장", 42, NOW, 42, NOW, null, null,
        )
    }
}
