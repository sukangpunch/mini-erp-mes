package com.minierp.core.change.facade

import com.minierp.core.change.domain.ChangeRequest
import com.minierp.core.change.dto.internal.ChangeExecutionDto
import com.minierp.core.change.policy.ChangeDriftCalculator
import com.minierp.core.change.service.ChangeRequestService
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.stereotype.Facade
import com.minierp.core.mes.workorder.dto.internal.WorkOrderChangePreviewDto
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.NOT_CHANGEABLE
import com.minierp.core.mes.workorder.service.WorkOrderChangeService
import org.springframework.transaction.annotation.Transactional

/**
 * 승인된 변경안을 실행한다. 변경안의 잠금, 작업지시 옮기기, 결과 남기기가 함께 커밋되거나 함께 되돌아간다.
 * 승인 뒤 상황이 바뀌었으면 옮기지 않고 실행 실패로 끝낸다. 실패도 커밋해야 하므로 오류를 던지지 않고 결과로 돌려준다(APV-03, APV-11).
 */
@Facade
class ChangeExecutionFacade(
    private val changeRequestService: ChangeRequestService,
    private val workOrderChangeService: WorkOrderChangeService,
) {

    @Transactional
    fun execute(changeRequestId: Long): ChangeExecutionDto {
        // 두 곳이 같은 변경안을 동시에 실행하지 못하게 먼저 잠근다. 뒤에 온 쪽은 실행됨을 본다(APV-06)
        val approved = changeRequestService.lockApproved(changeRequestId)
        val approvedPreview = changeRequestService.approvedPreviewOf(approved)

        val now = try {
            workOrderChangeService.preview(approvedPreview.workOrderNo, approvedPreview.to.equipmentCode, approvedPreview.to.workDate)
        } catch (e: BusinessException) {
            return failed(approved, approvedPreview, describe(e))
        }
        ChangeDriftCalculator.driftOf(approvedPreview, now)?.let { return failed(approved, approvedPreview, it) }

        // 미리보기 뒤에 늦게 온 사이클로 시작했으면 옮기지 못한다(WOC-01)
        if (!workOrderChangeService.move(now)) {
            return failed(approved, approvedPreview, describe(BusinessException(NOT_CHANGEABLE, listOf(now.workOrderNo))))
        }
        return ChangeExecutionDto(changeRequestService.markExecuted(approved), now)
    }

    private fun failed(
        approved: ChangeRequest,
        approvedPreview: WorkOrderChangePreviewDto,
        reason: String,
    ) = ChangeExecutionDto(changeRequestService.markFailed(approved, reason), approvedPreview)

    // 도구의 오류 글과 같은 모양으로 남긴다
    private fun describe(e: BusinessException): String {
        val details = e.details.takeIf { it.isNotEmpty() }?.joinToString(", ", " (", ")") ?: ""
        return "${e.errorCode.code}: ${e.errorCode.message}$details"
    }
}
