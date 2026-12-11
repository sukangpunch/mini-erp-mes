package com.minierp.core.mes.workorder.dto.internal

import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import java.time.LocalDateTime

/** 작업지시 하나와 교대별 실적을 더한 진척. 설비, 금형, 품목은 코드로 읽는다. 실적이 아직 없으면 수량이 0 이다. */
data class WorkOrderProgressDto(
    val workOrderNo: String,
    val equipmentCode: String,
    val moldCode: String,
    val itemCode: String,
    val plannedQty: Long,
    val plannedStartAt: LocalDateTime,
    val plannedEndAt: LocalDateTime,
    val status: WorkOrderStatus,
    val cycleCount: Long,
    /** 사이클 수 x 금형의 칸 수 */
    val producedQty: Long,
    val defectQty: Long,
    val goodQty: Long,
)
