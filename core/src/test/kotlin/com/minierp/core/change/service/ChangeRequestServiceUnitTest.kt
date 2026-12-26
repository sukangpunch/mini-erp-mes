package com.minierp.core.change.service

import com.minierp.core.change.domain.ChangeRequest
import com.minierp.core.change.domain.ChangeRequestStatus
import com.minierp.core.change.event.ChangeRequestEndedEvent
import com.minierp.core.change.event.ChangeRequestProposedEvent
import com.minierp.core.change.exception.ChangeRequestErrorCode.CHANGE_REQUEST_ALREADY_EXECUTED
import com.minierp.core.change.exception.ChangeRequestErrorCode.CHANGE_REQUEST_NOT_APPROVED
import com.minierp.core.change.exception.ChangeRequestErrorCode.CHANGE_REQUEST_NOT_FOUND
import com.minierp.core.change.exception.ChangeRequestErrorCode.CHANGE_REQUEST_NOT_PROPOSED
import com.minierp.core.change.exception.ChangeRequestErrorCode.CHANGE_REQUEST_WAITING
import com.minierp.core.change.mapper.ChangeRequestMapper
import com.minierp.core.gameclock.exception.GameClockErrorCode.CLOCK_CATCHING_UP
import com.minierp.core.gameclock.support.GameClock
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.exception.CommonErrorCode.INVALID_REQUEST
import com.minierp.core.mes.workorder.dto.internal.WaitingAssemblyDto
import com.minierp.core.mes.workorder.dto.internal.WorkOrderChangePreviewDto
import com.minierp.core.mes.workorder.dto.internal.WorkOrderPlaceDto
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import io.mockk.verifyOrder
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.context.ApplicationEventPublisher
import org.springframework.dao.DuplicateKeyException
import tools.jackson.databind.json.JsonMapper
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** 변경안의 등록, 승인, 거절이 상태의 화살표를 지키고 시계를 붙잡고 푸는지를 매퍼 없이 확인한다(APV-01, APV-02, APV-09, APV-10). */
class ChangeRequestServiceUnitTest {

    private val changeRequestMapper = mockk<ChangeRequestMapper>()
    private val gameClock = mockk<GameClock>()
    private val jsonMapper = JsonMapper.builder().findAndAddModules().build()
    private val clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE)
    private val applicationEventPublisher = mockk<ApplicationEventPublisher>()
    private val changeRequestService = ChangeRequestService(changeRequestMapper, gameClock, applicationEventPublisher, jsonMapper, clock)

    @BeforeEach
    fun `시계와 번호를 준비한다`() {
        every { gameClock.hold() } just runs
        every { applicationEventPublisher.publishEvent(any<Any>()) } just runs
        every { changeRequestMapper.findNextChangeRequestId() } returns ID
        every { changeRequestMapper.insertChangeRequest(any()) } just runs
    }

    @Nested
    @DisplayName("propose - 미리보기를 변경안으로 등록하고 시계를 붙잡는다")
    inner class Propose {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `요청과 옮기기 전의 자리와 미리보기를 등록됨으로 남기고 시계를 붙잡는다`() {
                // given
                every { changeRequestMapper.findPendingChangeRequest() } returns null
                val inserted = slot<ChangeRequest>()
                every { changeRequestMapper.insertChangeRequest(capture(inserted)) } just runs

                // when
                val proposed = changeRequestService.propose(PREVIEW, "eq03 고장", USER_ID)

                // then: 실행할 때 견줄 시작과 끝은 칸에, 보여 주기만 할 것은 JSON 에 둔다
                assertThat(proposed).isEqualTo(inserted.captured)
                assertThat(proposed.status).isEqualTo(ChangeRequestStatus.PROPOSED)
                assertThat(proposed.workOrderId).isEqualTo(100)
                assertThat(proposed.toEquipmentId).isEqualTo(5)
                assertThat(proposed.toWorkDate).isEqualTo(DAY)
                assertThat(proposed.fromEquipmentId).isEqualTo(3)
                assertThat(proposed.fromStartAt).isEqualTo(DAY.atTime(8, 0))
                assertThat(proposed.previewStartAt).isEqualTo(DAY.atTime(19, 0))
                assertThat(proposed.previewEndAt).isEqualTo(DAY.atTime(23, 10))
                assertThat(jsonMapper.readTree(proposed.previewJson)["waitingAssemblies"][0]["workOrderNo"].asString()).isEqualTo("WO-9")
                assertThat(proposed.proposedBy).isEqualTo(USER_ID)
                assertThat(proposed.proposedAt).isEqualTo(NOW)
                assertThat(proposed.decidedBy).isNull()
                // 커밋 전에 한 번 붙잡고, 그 사이 다른 곳이 켰을 수 있어 커밋 뒤에 한 번 더 붙잡게 알린다
                verifyOrder {
                    changeRequestMapper.insertChangeRequest(any())
                    gameClock.hold()
                    applicationEventPublisher.publishEvent(ChangeRequestProposedEvent(ID))
                }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `기다리는 변경안이 있으면 그 번호를 담아 409 로 거절하고 남기지 않는다`() {
                // given: APV-09-1
                every { changeRequestMapper.findPendingChangeRequest() } returns changeRequest(6, ChangeRequestStatus.APPROVED)

                // when & then
                assertThatThrownBy { changeRequestService.propose(PREVIEW, "eq03 고장", USER_ID) }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(CHANGE_REQUEST_WAITING)
                        assertThat(it.details).containsExactly("6")
                    }
                verify(exactly = 0) { changeRequestMapper.insertChangeRequest(any()) }
                verify(exactly = 0) { gameClock.hold() }
            }

            @Test
            fun `같은 때 다른 곳에서 먼저 올려 유일 인덱스에 막히면 먼저 올린 번호를 담아 거절한다`() {
                // given: 읽을 때는 없었는데 넣는 사이에 다른 등록이 커밋됐다
                every { changeRequestMapper.findPendingChangeRequest() } returnsMany listOf(null, changeRequest(8, ChangeRequestStatus.PROPOSED))
                every { changeRequestMapper.insertChangeRequest(any()) } throws DuplicateKeyException("uk_change_request_pending")

                // when & then
                assertThatThrownBy { changeRequestService.propose(PREVIEW, "eq03 고장", USER_ID) }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(CHANGE_REQUEST_WAITING)
                        assertThat(it.details).containsExactly("8")
                    }
                verify(exactly = 0) { gameClock.hold() }
            }

            @Test
            fun `까닭이 비었거나 1000 자를 넘으면 400 으로 거절한다`() {
                // given
                every { changeRequestMapper.findPendingChangeRequest() } returns null

                // when & then
                listOf(" ", "가".repeat(1_001)).forEach { reason ->
                    assertThatThrownBy { changeRequestService.propose(PREVIEW, reason, USER_ID) }
                        .isInstanceOfSatisfying(BusinessException::class.java) {
                            assertThat(it.errorCode).isEqualTo(INVALID_REQUEST)
                        }
                }
                verify(exactly = 0) { changeRequestMapper.insertChangeRequest(any()) }
            }

            @Test
            fun `따라잡는 시계라 붙잡지 못하면 그 오류를 그대로 올린다`() {
                // given: 서비스의 트랜잭션이 되돌아가 변경안이 남지 않는다
                every { changeRequestMapper.findPendingChangeRequest() } returns null
                every { gameClock.hold() } throws BusinessException(CLOCK_CATCHING_UP)

                // when & then
                assertThatThrownBy { changeRequestService.propose(PREVIEW, "eq03 고장", USER_ID) }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(CLOCK_CATCHING_UP)
                    }
            }
        }
    }

    @Nested
    @DisplayName("approve - 등록됨인 변경안을 승인한다")
    inner class Approve {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `승인됨으로 바꾸고 승인한 사람과 시각을 남기며 시계는 붙잡은 채 둔다`() {
                // given: APV-04, APV-05. 올린 사람이 승인한다
                every { changeRequestMapper.findChangeRequest(ID) } returns changeRequest(ID, ChangeRequestStatus.PROPOSED)
                every { changeRequestMapper.updateDecision(ID, ChangeRequestStatus.APPROVED, USER_ID, NOW) } returns 1

                // when
                val approved = changeRequestService.approve(ID, USER_ID)

                // then
                assertThat(approved.status).isEqualTo(ChangeRequestStatus.APPROVED)
                assertThat(approved.decidedBy).isEqualTo(USER_ID)
                assertThat(approved.decidedAt).isEqualTo(NOW)
                verify(exactly = 0) { applicationEventPublisher.publishEvent(any<Any>()) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 번호면 404 로 거절한다`() {
                // given
                every { changeRequestMapper.findChangeRequest(ID) } returns null

                // when & then
                assertThatThrownBy { changeRequestService.approve(ID, USER_ID) }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(CHANGE_REQUEST_NOT_FOUND)
                        assertThat(it.details).containsExactly("$ID")
                    }
            }

            @Test
            fun `등록됨이 아니면 그 상태를 담아 409 로 거절하고 바꾸지 않는다`() {
                // given: APV-02-1. 거절됨, 승인됨, 실행됨, 실행 실패
                ChangeRequestStatus.entries.filter { it != ChangeRequestStatus.PROPOSED }.forEach { status ->
                    every { changeRequestMapper.findChangeRequest(ID) } returns changeRequest(ID, status)

                    // when & then
                    assertThatThrownBy { changeRequestService.approve(ID, USER_ID) }
                        .isInstanceOfSatisfying(BusinessException::class.java) {
                            assertThat(it.errorCode).isEqualTo(CHANGE_REQUEST_NOT_PROPOSED)
                            assertThat(it.details).containsExactly("$ID: $status")
                        }
                }
                verify(exactly = 0) { changeRequestMapper.updateDecision(any(), any(), any(), any()) }
            }

            @Test
            fun `읽은 뒤 다른 곳에서 먼저 정했으면 409 로 거절한다`() {
                // given: 두 창에서 동시에 눌렀다. 고치는 SQL 은 등록됨인 줄만 고친다
                every { changeRequestMapper.findChangeRequest(ID) } returns changeRequest(ID, ChangeRequestStatus.PROPOSED)
                every { changeRequestMapper.updateDecision(ID, ChangeRequestStatus.APPROVED, USER_ID, NOW) } returns 0

                // when & then
                assertThatThrownBy { changeRequestService.approve(ID, USER_ID) }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(CHANGE_REQUEST_NOT_PROPOSED)
                    }
            }
        }
    }

    @Nested
    @DisplayName("reject - 등록됨인 변경안을 거절한다")
    inner class Reject {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `거절됨으로 바꾸고 커밋한 뒤 시계를 다시 켜 보도록 끝났다고 알린다`() {
                // given: APV-02, APV-10-1
                every { changeRequestMapper.findChangeRequest(ID) } returns changeRequest(ID, ChangeRequestStatus.PROPOSED)
                every { changeRequestMapper.updateDecision(ID, ChangeRequestStatus.REJECTED, USER_ID, NOW) } returns 1

                // when
                val rejected = changeRequestService.reject(ID, USER_ID)

                // then
                assertThat(rejected.status).isEqualTo(ChangeRequestStatus.REJECTED)
                verifyOrder {
                    changeRequestMapper.updateDecision(ID, ChangeRequestStatus.REJECTED, USER_ID, NOW)
                    applicationEventPublisher.publishEvent(ChangeRequestEndedEvent(ID))
                }
                verify(exactly = 0) { gameClock.resumeIfFree() }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `승인됨이면 409 로 거절하고 시계를 건드리지 않는다`() {
                // given: 승인한 것은 실행으로만 끝난다(APV-04)
                every { changeRequestMapper.findChangeRequest(ID) } returns changeRequest(ID, ChangeRequestStatus.APPROVED)

                // when & then
                assertThatThrownBy { changeRequestService.reject(ID, USER_ID) }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(CHANGE_REQUEST_NOT_PROPOSED)
                    }
                verify(exactly = 0) { applicationEventPublisher.publishEvent(any<Any>()) }
            }
        }
    }

    @Nested
    @DisplayName("getById - 변경안 하나를 읽는다")
    inner class GetById {

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 번호면 404 로 거절한다`() {
                // given
                every { changeRequestMapper.findChangeRequest(ID) } returns null

                // when & then
                assertThatThrownBy { changeRequestService.getById(ID) }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(CHANGE_REQUEST_NOT_FOUND)
                    }
            }
        }
    }

    @Nested
    @DisplayName("lockApproved - 실행하려고 승인된 변경안을 잠근다")
    inner class LockApproved {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `승인됨이면 잠근 줄을 돌려준다`() {
                // given
                every { changeRequestMapper.findChangeRequestForUpdate(ID) } returns changeRequest(ID, ChangeRequestStatus.APPROVED)

                // when & then
                assertThat(changeRequestService.lockApproved(ID).status).isEqualTo(ChangeRequestStatus.APPROVED)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `실행됨이면 CHANGE_REQUEST_ALREADY_EXECUTED 로 거절한다`() {
                // given: APV-06-2
                every { changeRequestMapper.findChangeRequestForUpdate(ID) } returns changeRequest(ID, ChangeRequestStatus.EXECUTED)

                // when & then
                assertThatThrownBy { changeRequestService.lockApproved(ID) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode", "details")
                    .containsExactly(CHANGE_REQUEST_ALREADY_EXECUTED, listOf("$ID"))
            }

            @Test
            fun `등록됨과 거절됨과 실행 실패는 CHANGE_REQUEST_NOT_APPROVED 에 그 상태를 담는다`() {
                // given: APV-06-1
                listOf(ChangeRequestStatus.PROPOSED, ChangeRequestStatus.REJECTED, ChangeRequestStatus.FAILED).forEach { status ->
                    every { changeRequestMapper.findChangeRequestForUpdate(ID) } returns changeRequest(ID, status)

                    // when & then
                    assertThatThrownBy { changeRequestService.lockApproved(ID) }
                        .isInstanceOf(BusinessException::class.java)
                        .extracting("errorCode", "details")
                        .containsExactly(CHANGE_REQUEST_NOT_APPROVED, listOf("$ID: $status"))
                }
            }

            @Test
            fun `없는 번호면 CHANGE_REQUEST_NOT_FOUND 로 거절한다`() {
                // given
                every { changeRequestMapper.findChangeRequestForUpdate(ID) } returns null

                // when & then
                assertThatThrownBy { changeRequestService.lockApproved(ID) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode", "details")
                    .containsExactly(CHANGE_REQUEST_NOT_FOUND, listOf("$ID"))
            }
        }
    }

    @Nested
    @DisplayName("approvedPreviewOf - 승인 때 보여 준 미리보기를 되살린다")
    inner class ApprovedPreviewOf {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `등록할 때 적은 미리보기 JSON 을 같은 값으로 읽는다`() {
                // given
                val saved = changeRequest(ID, ChangeRequestStatus.APPROVED).copy(previewJson = jsonMapper.writeValueAsString(PREVIEW))

                // when & then
                assertThat(changeRequestService.approvedPreviewOf(saved)).isEqualTo(PREVIEW)
            }
        }
    }

    @Nested
    @DisplayName("markExecuted, markFailed - 실행한 결과를 남기고 시계를 풀어 본다")
    inner class MarkExecution {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `실행됨이면 실행한 시각을 남기고 끝났다고 알린다`() {
                // given
                every { changeRequestMapper.updateExecution(ID, ChangeRequestStatus.EXECUTED, NOW, null) } returns 1

                // when
                val executed = changeRequestService.markExecuted(changeRequest(ID, ChangeRequestStatus.APPROVED))

                // then: 시계는 커밋 뒤에 풀어 본다(APV-10)
                assertThat(executed.status).isEqualTo(ChangeRequestStatus.EXECUTED)
                assertThat(executed.executedAt).isEqualTo(NOW)
                verify(exactly = 1) { applicationEventPublisher.publishEvent(ChangeRequestEndedEvent(ID)) }
            }

            @Test
            fun `실행 실패면 시각과 까닭을 남기고 끝났다고 알린다`() {
                // given: APV-03-1
                every { changeRequestMapper.updateExecution(ID, ChangeRequestStatus.FAILED, NOW, "자리가 바뀜") } returns 1

                // when
                val failed = changeRequestService.markFailed(changeRequest(ID, ChangeRequestStatus.APPROVED), "자리가 바뀜")

                // then
                assertThat(failed.status).isEqualTo(ChangeRequestStatus.FAILED)
                assertThat(failed.failureReason).isEqualTo("자리가 바뀜")
                verify(exactly = 1) { applicationEventPublisher.publishEvent(ChangeRequestEndedEvent(ID)) }
            }

            @Test
            fun `까닭이 1000자를 넘으면 칸에 맞게 자른다`() {
                // given: 미리보기의 오류 글이 길 수 있다
                every { changeRequestMapper.updateExecution(ID, ChangeRequestStatus.FAILED, NOW, any()) } returns 1

                // when
                val failed = changeRequestService.markFailed(changeRequest(ID, ChangeRequestStatus.APPROVED), "가".repeat(1_200))

                // then
                assertThat(failed.failureReason).hasSize(1_000)
            }
        }
    }

    private fun changeRequest(
        changeRequestId: Long,
        status: ChangeRequestStatus,
    ): ChangeRequest {
        val decided = status != ChangeRequestStatus.PROPOSED
        val executed = status == ChangeRequestStatus.EXECUTED || status == ChangeRequestStatus.FAILED
        return ChangeRequest(
            changeRequestId, 100, status, 5, DAY, 3, DAY, DAY.atTime(8, 0), DAY.atTime(11, 20), DAY.atTime(19, 0), DAY.atTime(23, 10),
            "{}", "eq03 고장", USER_ID, NOW,
            decidedBy = if (decided) USER_ID else null,
            decidedAt = if (decided) NOW else null,
            executedAt = if (executed) NOW else null,
            failureReason = if (status == ChangeRequestStatus.FAILED) "바뀜" else null,
        )
    }

    companion object {
        private val ZONE: ZoneId = ZoneId.of("Asia/Seoul")
        private val NOW: LocalDateTime = LocalDateTime.of(2026, 11, 24, 9, 0)
        private val DAY: LocalDate = LocalDate.of(2026, 11, 24)
        private const val ID = 7L
        private const val USER_ID = 42L

        private val PREVIEW = WorkOrderChangePreviewDto(
            workOrderId = 100,
            workOrderNo = "WO-1",
            from = WorkOrderPlaceDto(3, "eq03", DAY, DAY.atTime(8, 0), DAY.atTime(11, 20)),
            to = WorkOrderPlaceDto(5, "eq05", DAY, DAY.atTime(19, 0), DAY.atTime(23, 10)),
            needsSetup = false,
            waitingAssemblies = listOf(WaitingAssemblyDto("WO-9", "as01", DAY.plusDays(1))),
            setupAddedWorkOrders = emptyList(),
            orderNo = "SO-1",
            lineNo = 1,
            dueDate = LocalDate.of(2026, 11, 27),
            dueAtRisk = false,
        )
    }
}
