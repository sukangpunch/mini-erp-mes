package com.minierp.core.change.dto.response

import com.fasterxml.jackson.annotation.JsonRawValue
import com.minierp.core.change.domain.ChangeRequest
import com.minierp.core.change.domain.ChangeRequestStatus
import java.time.LocalDateTime

/**
 * 승인 화면에 보여 줄 변경안. 무엇을 어디로 옮기는지와 그 영향은 승인 때 보여 준 미리보기(preview) 그대로다.
 * 사람은 번호(proposedBy, decidedBy)로 남긴다.
 */
data class ChangeRequestResponse(
    val changeRequestId: Long,
    val status: ChangeRequestStatus,
    @get:JsonRawValue
    val preview: String,
    val reason: String,
    val proposedBy: Long,
    val proposedAt: LocalDateTime,
    val decidedBy: Long?,
    val decidedAt: LocalDateTime?,
    val executedAt: LocalDateTime?,
    val failureReason: String?,
) {
    companion object {
        fun from(changeRequest: ChangeRequest) = ChangeRequestResponse(
            changeRequestId = changeRequest.changeRequestId,
            status = changeRequest.status,
            preview = changeRequest.previewJson,
            reason = changeRequest.reason,
            proposedBy = changeRequest.proposedBy,
            proposedAt = changeRequest.proposedAt,
            decidedBy = changeRequest.decidedBy,
            decidedAt = changeRequest.decidedAt,
            executedAt = changeRequest.executedAt,
            failureReason = changeRequest.failureReason,
        )
    }
}
