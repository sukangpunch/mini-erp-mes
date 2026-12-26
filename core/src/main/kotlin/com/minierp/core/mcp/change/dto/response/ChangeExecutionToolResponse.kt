package com.minierp.core.mcp.change.dto.response

import com.minierp.core.change.domain.ChangeRequestStatus
import com.minierp.core.change.dto.internal.ChangeExecutionDto
import com.minierp.core.mcp.support.ChangeRequestLinked
import com.minierp.core.mcp.workorder.dto.response.WorkOrderPlaceToolResponse

/** 실행한 변경안과 작업지시가 옮겨 간 자리. */
data class ChangeExecutionToolResponse(
    override val changeRequestId: Long,
    val status: ChangeRequestStatus,
    val workOrderNo: String,
    val from: WorkOrderPlaceToolResponse,
    val to: WorkOrderPlaceToolResponse,
) : ChangeRequestLinked {
    companion object {
        fun from(execution: ChangeExecutionDto) = ChangeExecutionToolResponse(
            execution.changeRequest.changeRequestId,
            execution.changeRequest.status,
            execution.preview.workOrderNo,
            WorkOrderPlaceToolResponse.from(execution.preview.from),
            WorkOrderPlaceToolResponse.from(execution.preview.to),
        )
    }
}
