package com.minierp.core.mcp.workorder.dto.response

import com.minierp.core.change.domain.ChangeRequest
import com.minierp.core.change.domain.ChangeRequestStatus
import com.minierp.core.mcp.support.ChangeRequestLinked
import com.minierp.core.mes.workorder.dto.internal.WorkOrderChangePreviewDto

/** 등록한 변경안. 사람이 승인 화면에서 보는 미리보기와 같은 것을 돌려준다. */
data class WorkOrderChangeProposalToolResponse(
    override val changeRequestId: Long,
    val status: ChangeRequestStatus,
    val preview: WorkOrderChangePreviewToolResponse,
) : ChangeRequestLinked {
    companion object {
        fun of(
            changeRequest: ChangeRequest,
            preview: WorkOrderChangePreviewDto,
        ) = WorkOrderChangeProposalToolResponse(changeRequest.changeRequestId, changeRequest.status, WorkOrderChangePreviewToolResponse.from(preview))
    }
}
