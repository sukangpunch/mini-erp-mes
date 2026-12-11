package com.minierp.core.mcp.workorder.dto.response

import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.dto.internal.WorkOrderProgressDto
import java.time.LocalDateTime

/** 작업지시 하나와 그 진척. 만든 수량 = 사이클 수 x 금형의 칸 수, 양품 = 만든 수량 - 불량. 실적이 없으면 0 이다. */
data class WorkOrderToolResponse(
    val workOrderNo: String,
    val equipmentCode: String,
    val moldCode: String,
    val itemCode: String,
    val status: WorkOrderStatus,
    val plannedQty: Long,
    val plannedStartAt: LocalDateTime,
    val plannedEndAt: LocalDateTime,
    val cycleCount: Long,
    val producedQty: Long,
    val defectQty: Long,
    val goodQty: Long,
) {
    companion object {
        fun from(row: WorkOrderProgressDto) = WorkOrderToolResponse(
            workOrderNo = row.workOrderNo,
            equipmentCode = row.equipmentCode,
            moldCode = row.moldCode,
            itemCode = row.itemCode,
            status = row.status,
            plannedQty = row.plannedQty,
            plannedStartAt = row.plannedStartAt,
            plannedEndAt = row.plannedEndAt,
            cycleCount = row.cycleCount,
            producedQty = row.producedQty,
            defectQty = row.defectQty,
            goodQty = row.goodQty,
        )
    }
}
