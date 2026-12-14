package com.minierp.core.erp.salesorder.dto.internal

import java.time.LocalDate

/** 납기 위험을 판단할 수주 줄 하나. 예약된 양품과 남은 작업지시는 매퍼가 DB에서 모아 온다(DLR-01, DLR-07). */
data class DeliveryRiskLineDto(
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
)
