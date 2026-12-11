package com.minierp.core.mcp.equipment.dto.response

import com.minierp.core.mes.workorder.dto.internal.CurrentProgressDto

/** 설비에서 도는 작업지시. 도는 것이 없으면 그 작업일에 내려간 가장 이른 것이다. 만든 수량은 사이클 수 x 금형의 칸 수다. */
data class CurrentWorkOrderToolResponse(
    val workOrderNo: String,
    val itemCode: String,
    val plannedQty: Long,
    val producedQty: Long,
) {
    companion object {
        fun from(progress: CurrentProgressDto) = CurrentWorkOrderToolResponse(
            workOrderNo = progress.workOrderNo,
            itemCode = progress.itemCode,
            plannedQty = progress.plannedQty,
            producedQty = progress.producedQty,
        )
    }
}
