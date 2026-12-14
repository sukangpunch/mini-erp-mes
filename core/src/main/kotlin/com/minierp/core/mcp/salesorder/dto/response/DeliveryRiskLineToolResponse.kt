package com.minierp.core.mcp.salesorder.dto.response

import com.minierp.core.erp.salesorder.dto.internal.DeliveryRiskLineDto
import java.time.LocalDate

data class DeliveryRiskLineToolResponse(
    val orderNo: String,
    val lineNo: Long,
    val itemCode: String,
    val itemName: String,
    val dueDate: LocalDate,
    val orderQty: Long,
    val reservedQty: Long,
    val shortageQty: Long,
    val remainingWorkOrderCount: Long,
    val remainingPlannedQty: Long,
) {
    companion object {
        fun from(line: DeliveryRiskLineDto) = DeliveryRiskLineToolResponse(
            orderNo = line.orderNo,
            lineNo = line.lineNo,
            itemCode = line.itemCode,
            itemName = line.itemName,
            dueDate = line.dueDate,
            orderQty = line.orderQty,
            reservedQty = line.reservedQty,
            shortageQty = line.shortageQty,
            remainingWorkOrderCount = line.remainingWorkOrderCount,
            remainingPlannedQty = line.remainingPlannedQty,
        )
    }
}
