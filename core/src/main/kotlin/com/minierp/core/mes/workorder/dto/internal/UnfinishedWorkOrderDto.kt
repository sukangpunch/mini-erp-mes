package com.minierp.core.mes.workorder.dto.internal

import java.time.LocalDateTime

/**
 * 설비에 거는 끝나지 않은 작업지시. 금형과 품목은 코드로 붙인다.
 *
 * @param orderNo 생산오더가 가리키는 수주 줄의 수주번호. 확인 카드에서 줄과 작업지시를 묶는다
 */
data class UnfinishedWorkOrderDto(
    val equipmentId: Long,
    val workOrderNo: String,
    val moldCode: String,
    val itemCode: String,
    val plannedQty: Long,
    val plannedStartAt: LocalDateTime,
    val plannedEndAt: LocalDateTime,
    val orderNo: String,
    val lineNo: Long,
)
