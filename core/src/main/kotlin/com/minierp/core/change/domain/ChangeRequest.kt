package com.minierp.core.change.domain

import com.minierp.core.global.domain.MirrorsTable
import java.time.LocalDate
import java.time.LocalDateTime

/** 에이전트가 올린 작업지시 변경안 하나. 시각은 모두 게임 시각이다. */
@MirrorsTable("change_request")
data class ChangeRequest(
    val changeRequestId: Long,
    val workOrderId: Long,
    val status: ChangeRequestStatus,
    val toEquipmentId: Long,
    val toWorkDate: LocalDate,
    /** 등록할 때의 자리. 작업지시가 바뀐 뒤에도 무엇에서 옮겼는지 남긴다 */
    val fromEquipmentId: Long,
    val fromWorkDate: LocalDate,
    val fromStartAt: LocalDateTime,
    val fromEndAt: LocalDateTime,
    /** 승인 때 보여 준 시작과 끝. 실행할 때 다시 계산해 견준다(APV-03) */
    val previewStartAt: LocalDateTime,
    val previewEndAt: LocalDateTime,
    /** 승인 때 보여 준 미리보기 전체(JSON) */
    val previewJson: String,
    val reason: String,
    val proposedBy: Long,
    val proposedAt: LocalDateTime,
    val decidedBy: Long?,
    val decidedAt: LocalDateTime?,
    val executedAt: LocalDateTime?,
    val failureReason: String?,
)
