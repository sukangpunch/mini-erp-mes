package com.minierp.core.flow.dto.internal

import java.time.LocalDateTime

/** 확인하면 설비로 갈 작업지시 하나. 카드에서 그 수주 줄 아래에 보인다(CNF-01-1). */
data class ConfirmationWorkOrderDto(
    val orderNo: String,
    val lineNo: Long,
    val equipmentCode: String,
    val workOrderNo: String,
    val moldCode: String,
    val itemCode: String,
    val plannedQty: Long,
    val plannedStartAt: LocalDateTime,
    val plannedEndAt: LocalDateTime,
)
