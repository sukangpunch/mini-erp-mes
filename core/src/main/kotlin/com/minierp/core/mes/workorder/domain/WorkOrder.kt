package com.minierp.core.mes.workorder.domain

import com.minierp.core.global.domain.MirrorsTable
import java.time.LocalDate
import java.time.LocalDateTime

/** 작업지시. 어느 설비에서 어느 금형으로 어느 작업일에 몇 개. 작업일을 넘기지 않는다. */
@MirrorsTable("work_order")
data class WorkOrder(
    val workOrderId: Long,
    val workOrderNo: String,
    val productionOrderId: Long,
    val equipmentId: Long,
    val moldId: Long,
    /** 작업일. 06시에 시작해 다음 날 06시에 끝난다 */
    val workDate: LocalDate,
    /** 그 설비의 그 작업일에 몇 번째 작업인가 */
    val seqNo: Long,
    val plannedQty: Long,
    /** 셋업이 있으면 셋업을 시작하는 시각 */
    val plannedStartAt: LocalDateTime,
    val plannedEndAt: LocalDateTime,
    val status: WorkOrderStatus,
)
