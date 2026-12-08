package com.minierp.core.mes.workorder.fixture

import java.time.LocalDate
import java.time.LocalDateTime

/** 테스트가 확인하려고 읽는 작업지시 한 건. 어느 수주의 무엇을 어느 설비와 금형으로 언제 몇 개. */
data class WorkOrderRow(
    val workOrderNo: String,
    val orderNo: String,
    val itemCode: String,
    val equipmentCode: String,
    val moldCode: String,
    val workDate: LocalDate,
    val seqNo: Long,
    val plannedQty: Long,
    val plannedStartAt: LocalDateTime,
    val plannedEndAt: LocalDateTime,
    val status: String,
)
