package com.minierp.core.mes.workorder.dto.response

import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.dto.internal.WorkOrderSummaryDto
import java.time.LocalDate
import java.time.LocalDateTime

data class WorkOrderSummaryResponse(
    val workOrderNo: String,
    val equipmentCode: String,
    val moldCode: String,
    val itemCode: String,
    val workDate: LocalDate,
    val plannedQty: Long,
    val plannedStartAt: LocalDateTime,
    val plannedEndAt: LocalDateTime,
    val status: WorkOrderStatus,
) {
    companion object {
        fun from(summary: WorkOrderSummaryDto) = WorkOrderSummaryResponse(
            workOrderNo = summary.workOrderNo,
            equipmentCode = summary.equipmentCode,
            moldCode = summary.moldCode,
            itemCode = summary.itemCode,
            workDate = summary.workDate,
            plannedQty = summary.plannedQty,
            plannedStartAt = summary.plannedStartAt,
            plannedEndAt = summary.plannedEndAt,
            status = summary.status,
        )
    }
}
