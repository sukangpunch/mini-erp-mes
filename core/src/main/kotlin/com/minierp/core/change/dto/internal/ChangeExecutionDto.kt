package com.minierp.core.change.dto.internal

import com.minierp.core.change.domain.ChangeRequest
import com.minierp.core.mes.workorder.dto.internal.WorkOrderChangePreviewDto

/** 실행한 변경안과 그 자리. 실행 실패면 변경안의 상태가 실행 실패이고 까닭이 있다(APV-03). */
data class ChangeExecutionDto(
    val changeRequest: ChangeRequest,
    val preview: WorkOrderChangePreviewDto,
)
