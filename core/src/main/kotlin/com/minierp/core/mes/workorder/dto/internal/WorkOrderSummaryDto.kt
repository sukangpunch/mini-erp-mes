package com.minierp.core.mes.workorder.dto.internal

import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import java.time.LocalDate
import java.time.LocalDateTime

/** 작업지시 목록의 한 줄. 설비, 금형, 품목은 번호 대신 코드로 읽는다. */
data class WorkOrderSummaryDto(
    val workOrderNo: String,
    val equipmentCode: String,
    val moldCode: String,
    val itemCode: String,
    val workDate: LocalDate,
    val plannedQty: Long,
    val plannedStartAt: LocalDateTime,
    val plannedEndAt: LocalDateTime,
    val status: WorkOrderStatus,
)
