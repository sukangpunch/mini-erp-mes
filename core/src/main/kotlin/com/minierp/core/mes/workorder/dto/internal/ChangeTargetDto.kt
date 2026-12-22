package com.minierp.core.mes.workorder.dto.internal

import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 옮길 작업지시와 그것을 옮길 때 보는 것. 금형의 칸 수, 생산오더의 위아래, 수주 줄의 납기.
 *
 * @param parentProductionOrderId 사출이면 그 성형품을 쓰는 조립의 생산오더. 조립이면 비어 있다
 */
data class ChangeTargetDto(
    val workOrderId: Long,
    val workOrderNo: String,
    val status: WorkOrderStatus,
    val equipmentId: Long,
    val equipmentCode: String,
    val moldId: Long,
    val moldCode: String,
    val cavityCount: Long,
    val workDate: LocalDate,
    val plannedQty: Long,
    val plannedStartAt: LocalDateTime,
    val plannedEndAt: LocalDateTime,
    val productionOrderId: Long,
    val parentProductionOrderId: Long?,
    val orderNo: String,
    val lineNo: Long,
    val dueDate: LocalDate,
)
