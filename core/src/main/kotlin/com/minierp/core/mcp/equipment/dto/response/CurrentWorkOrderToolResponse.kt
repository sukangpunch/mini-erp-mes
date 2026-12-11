package com.minierp.core.mcp.equipment.dto.response

import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.dto.internal.CurrentProgressDto

/**
 * 설비에 걸린 작업지시. RUNNING 이면 도는 중이고, 도는 것이 없으면 그 작업일에 내려간 가장 이른 것(RELEASED, 아직 시작 전)이다.
 * 만든 수량은 사이클 수 x 금형의 칸 수다.
 */
data class CurrentWorkOrderToolResponse(
    val workOrderNo: String,
    val status: WorkOrderStatus,
    val itemCode: String,
    val plannedQty: Long,
    val producedQty: Long,
) {
    companion object {
        fun from(progress: CurrentProgressDto) = CurrentWorkOrderToolResponse(
            workOrderNo = progress.workOrderNo,
            status = progress.status,
            itemCode = progress.itemCode,
            plannedQty = progress.plannedQty,
            producedQty = progress.producedQty,
        )
    }
}
