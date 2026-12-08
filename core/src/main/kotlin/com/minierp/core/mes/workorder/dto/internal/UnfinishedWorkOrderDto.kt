package com.minierp.core.mes.workorder.dto.internal

import java.time.LocalDateTime

/** 설비에 거는 끝나지 않은 작업지시. 금형과 품목은 코드로 붙인다. */
data class UnfinishedWorkOrderDto(
    val equipmentId: Long,
    val workOrderNo: String,
    val moldCode: String,
    val itemCode: String,
    val plannedQty: Long,
    val plannedStartAt: LocalDateTime,
    val plannedEndAt: LocalDateTime,
)
