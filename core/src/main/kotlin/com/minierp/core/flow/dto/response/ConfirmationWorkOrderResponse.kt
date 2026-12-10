package com.minierp.core.flow.dto.response

import com.minierp.core.flow.dto.internal.ConfirmationWorkOrderDto
import java.time.LocalDateTime

/** 확인하면 설비로 갈 작업지시. orderNo 와 lineNo 로 계획한 줄 아래에 묶는다. */
data class ConfirmationWorkOrderResponse(
    val orderNo: String,
    val lineNo: Long,
    val equipmentCode: String,
    val workOrderNo: String,
    val moldCode: String,
    val itemCode: String,
    val plannedQty: Long,
    val plannedStartAt: LocalDateTime,
    val plannedEndAt: LocalDateTime,
) {
    companion object {
        fun from(workOrder: ConfirmationWorkOrderDto) = ConfirmationWorkOrderResponse(
            workOrder.orderNo,
            workOrder.lineNo,
            workOrder.equipmentCode,
            workOrder.workOrderNo,
            workOrder.moldCode,
            workOrder.itemCode,
            workOrder.plannedQty,
            workOrder.plannedStartAt,
            workOrder.plannedEndAt,
        )
    }
}
