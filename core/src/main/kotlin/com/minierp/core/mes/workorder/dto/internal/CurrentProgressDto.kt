package com.minierp.core.mes.workorder.dto.internal

import com.minierp.core.mes.workorder.domain.WorkOrderStatus

/**
 * 설비 한 대의 지금 작업지시와 그 실적의 합(SCR-06, SCR-07). 품목은 코드로 붙인다.
 * 만든 수량과 사이클 수는 교대마다 다시 센 실적을 더한 것이다. 실적이 아직 없으면 0 이다.
 */
data class CurrentProgressDto(
    val equipmentId: Long,
    val workOrderNo: String,
    /** 도는 것이 없으면 그 작업일에 내려간 것을 고르므로 RELEASED 일 수 있다 */
    val status: WorkOrderStatus,
    val itemCode: String,
    val plannedQty: Long,
    val producedQty: Long,
    val cycleCount: Long,
)
