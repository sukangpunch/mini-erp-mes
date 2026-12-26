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
import com.minierp.core.gameclock.support.GameClock
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.exception.CommonErrorCode.INVALID_REQUEST
import com.minierp.core.mes.workorder.dto.internal.WorkOrderChangePreviewDto
import org.springframework.context.ApplicationEventPublisher
import org.springframework.dao.DuplicateKeyException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.json.JsonMapper
import java.time.Clock
import java.time.LocalDateTime

/** 에이전트의 변경안을 등록하고 사람이 승인하거나 거절한다. 기다리는 변경안은 게임 시계를 붙잡는다(APV-10). */
@Service
class ChangeRequestService(
    private val changeRequestMapper: ChangeRequestMapper,

    private val gameClock: GameClock,
    private val applicationEventPublisher: ApplicationEventPublisher,
    private val jsonMapper: JsonMapper,
    private val clock: Clock,
) {

    /**
     * 미리보기를 등록됨인 변경안으로 남기고 시계를 붙잡는다. 기다리는 변경안이 있으면 그 번호로 거절한다(APV-09).
     * 붙잡은 뒤 커밋이 실패하면 시계만 멈춘 채 남는다. 붙잡는 변경안이 없으니 사람이 켤 수 있다.
     * 시계를 푸는 것은 커밋 뒤의 ChangeRequestClockListener 가 한다.
     */
    @Transactional
    fun propose(
        preview: WorkOrderChangePreviewDto,
        reason: String,
        proposedBy: Long,
    ): ChangeRequest {
        checkReason(reason)
        changeRequestMapper.findPendingChangeRequest()?.let { throw waiting(it) }

        val changeRequest = ChangeRequest(
            changeRequestId = changeRequestMapper.findNextChangeRequestId(),
            workOrderId = preview.workOrderId,
            status = ChangeRequestStatus.PROPOSED,
            toEquipmentId = preview.to.equipmentId,
            toWorkDate = preview.to.workDate,
            fromEquipmentId = preview.from.equipmentId,
            fromWorkDate = preview.from.workDate,
            fromStartAt = preview.from.startAt,
            fromEndAt = preview.from.endAt,
            previewStartAt = preview.to.startAt,
            previewEndAt = preview.to.endAt,
            previewJson = jsonMapper.writeValueAsString(preview),
            reason = reason,
            proposedBy = proposedBy,
            proposedAt = LocalDateTime.now(clock),
            decidedBy = null,
            decidedAt = null,
            executedAt = null,
            failureReason = null,
        )
        try {
            changeRequestMapper.insertChangeRequest(changeRequest)
        } catch (e: DuplicateKeyException) {
            // 읽은 뒤 다른 곳에서 먼저 올렸다. 유일 인덱스가 막은 것을 같은 거절로 알린다
            throw changeRequestMapper.findPendingChangeRequest()?.let { waiting(it) } ?: e
        }

        // 따라잡는 중인지 여기서 보고 바로 멈춘다. 커밋 전에 다른 곳이 켰을 수 있어 커밋 뒤에 한 번 더 붙잡는다
        gameClock.hold()
        applicationEventPublisher.publishEvent(ChangeRequestProposedEvent(changeRequest.changeRequestId))
        return changeRequest
    }

    private fun checkReason(reason: String) {
        if (reason.isBlank() || reason.length > REASON_LENGTH) {
            throw BusinessException(INVALID_REQUEST, listOf("reason 은 1 ~ $REASON_LENGTH 자여야 합니다: ${reason.length}자"))
        }
    }

    /** 승인해도 실행될 때까지 시계는 붙잡힌 채다(APV-04). 올린 사람도 승인할 수 있다(APV-05). */
    @Transactional
    fun approve(
        changeRequestId: Long,
        decidedBy: Long,
    ): ChangeRequest = decide(changeRequestId, ChangeRequestStatus.APPROVED, decidedBy)

    /** 거절하면 끝난다. 다른 손이 없고 사람이 멈춰 두지 않았으면 시계가 다시 간다(APV-02, APV-10). */
    @Transactional
    fun reject(
        changeRequestId: Long,
        decidedBy: Long,
    ): ChangeRequest {
        val rejected = decide(changeRequestId, ChangeRequestStatus.REJECTED, decidedBy)
        // 커밋되지 않은 거절로 시계를 켜지 않도록 커밋 뒤에 켤지 본다
        applicationEventPublisher.publishEvent(ChangeRequestEndedEvent(changeRequestId))
        return rejected
    }

    private fun decide(
        changeRequestId: Long,
        status: ChangeRequestStatus,
        decidedBy: Long,
    ): ChangeRequest {
        val found = getById(changeRequestId)
        if (found.status != ChangeRequestStatus.PROPOSED) throw notProposed(found)

        val decidedAt = LocalDateTime.now(clock)
        // 읽은 뒤 다른 곳에서 먼저 정했으면 고친 줄이 없다
        if (changeRequestMapper.updateDecision(changeRequestId, status, decidedBy, decidedAt) == 0) {
            throw notProposed(getById(changeRequestId))
        }
        return found.copy(status = status, decidedBy = decidedBy, decidedAt = decidedAt)
    }

    /**
     * 실행하려고 잠근다. 승인됨만 실행하고, 실행됨은 따로 알린다. 어느 경우에도 작업지시를 두 번 바꾸지 않는다(APV-06).
     * 잠금은 부른 쪽의 트랜잭션이 끝날 때 풀린다.
     */
    @Transactional
    fun lockApproved(changeRequestId: Long): ChangeRequest {
        val found = changeRequestMapper.findChangeRequestForUpdate(changeRequestId)
            ?: throw BusinessException(CHANGE_REQUEST_NOT_FOUND, listOf("$changeRequestId"))
        return when (found.status) {
            ChangeRequestStatus.APPROVED -> found
            ChangeRequestStatus.EXECUTED -> throw BusinessException(CHANGE_REQUEST_ALREADY_EXECUTED, listOf("$changeRequestId"))
            ChangeRequestStatus.PROPOSED,
            ChangeRequestStatus.REJECTED,
            ChangeRequestStatus.FAILED,
            -> throw BusinessException(CHANGE_REQUEST_NOT_APPROVED, listOf("$changeRequestId: ${found.status}"))
        }
    }

    /** 등록할 때 적어 둔, 승인 때 보여 준 미리보기. 실행할 때 지금의 것과 견준다(APV-03). */
    fun approvedPreviewOf(changeRequest: ChangeRequest): WorkOrderChangePreviewDto =
        jsonMapper.readValue(changeRequest.previewJson, WorkOrderChangePreviewDto::class.java)

    /** 실행됨으로 끝낸다. 시계는 커밋 뒤에 풀어 본다(APV-10). */
    @Transactional
    fun markExecuted(approved: ChangeRequest): ChangeRequest = endExecution(approved, ChangeRequestStatus.EXECUTED, null)

    /** 승인 뒤 상황이 바뀌어 실행 실패로 끝낸다(APV-03). 까닭은 칸의 길이에 맞게 자른다. */
    @Transactional
    fun markFailed(
        approved: ChangeRequest,
        reason: String,
    ): ChangeRequest = endExecution(approved, ChangeRequestStatus.FAILED, reason.take(REASON_LENGTH))

    private fun endExecution(
        approved: ChangeRequest,
        status: ChangeRequestStatus,
        failureReason: String?,
    ): ChangeRequest {
        val executedAt = LocalDateTime.now(clock)
        // 잠근 뒤에 고치므로 승인됨이 아닐 수 없다
        check(changeRequestMapper.updateExecution(approved.changeRequestId, status, executedAt, failureReason) == 1) {
            "잠근 변경안이 승인됨이 아니다: ${approved.changeRequestId}"
        }

        applicationEventPublisher.publishEvent(ChangeRequestEndedEvent(approved.changeRequestId))
        return approved.copy(status = status, executedAt = executedAt, failureReason = failureReason)
    }

    @Transactional(readOnly = true)
    fun getById(changeRequestId: Long): ChangeRequest =
        changeRequestMapper.findChangeRequest(changeRequestId)
            ?: throw BusinessException(CHANGE_REQUEST_NOT_FOUND, listOf("$changeRequestId"))

    /** 최근에 올린 것부터. 상태가 null 이면 모든 상태다. */
    @Transactional(readOnly = true)
    fun findAll(status: ChangeRequestStatus?): List<ChangeRequest> = changeRequestMapper.findChangeRequests(status)

    /** 등록됨이나 승인됨인 변경안. 없으면 null 이다. */
    @Transactional(readOnly = true)
    fun findPending(): ChangeRequest? = changeRequestMapper.findPendingChangeRequest()

    private fun waiting(pending: ChangeRequest) = BusinessException(CHANGE_REQUEST_WAITING, listOf("${pending.changeRequestId}"))

    private fun notProposed(changeRequest: ChangeRequest) =
        BusinessException(CHANGE_REQUEST_NOT_PROPOSED, listOf("${changeRequest.changeRequestId}: ${changeRequest.status}"))

    companion object {
        // reason 칸의 길이(VARCHAR2(1000 CHAR))
        private const val REASON_LENGTH = 1_000
    }
}
