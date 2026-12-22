package com.minierp.core.mcp.workorder.dto.response

import com.minierp.core.mes.workorder.dto.internal.WorkOrderChangePreviewDto

/** 작업지시 변경 미리보기 도구의 답. 실행하지 않은 계산이다. */
data class WorkOrderChangePreviewToolResponse(
    val workOrderNo: String,
    val from: WorkOrderPlaceToolResponse,
    val to: WorkOrderPlaceToolResponse,
    val needsSetup: Boolean,
    val waitingAssemblies: List<WaitingAssemblyToolResponse>,
    val setupAddedWorkOrders: List<SetupAddedToolResponse>,
    val salesOrder: SalesOrderLineToolResponse,
    val dueAtRisk: Boolean,
) {
    companion object {
        fun from(preview: WorkOrderChangePreviewDto) = WorkOrderChangePreviewToolResponse(
            workOrderNo = preview.workOrderNo,
            from = WorkOrderPlaceToolResponse.from(preview.from),
            to = WorkOrderPlaceToolResponse.from(preview.to),
            needsSetup = preview.needsSetup,
            waitingAssemblies = preview.waitingAssemblies.map(WaitingAssemblyToolResponse::from),
            setupAddedWorkOrders = preview.setupAddedWorkOrders.map(SetupAddedToolResponse::from),
            salesOrder = SalesOrderLineToolResponse(preview.orderNo, preview.lineNo, preview.dueDate),
            dueAtRisk = preview.dueAtRisk,
        )
    }
}
