package com.minierp.core.mes.workorder.dto.internal

import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 옮겨 갈 설비에서 그 작업일까지의 마지막 작업지시. 언제 비는지와 어떤 금형이 올라가 있는지를 알려 준다.
 * 계획보다 늦게 돌고 있으면 남은 수량과 사이클 타임으로 끝을 어림한다(WOC-12).
 *
 * @param remainingQty 지시 수량 - 지금까지 만든 수량. 0 보다 작지 않다
 */
data class PrecedingWorkDto(
    val moldId: Long,
    val workDate: LocalDate,
    val plannedEndAt: LocalDateTime,
    val status: WorkOrderStatus,
    val remainingQty: Long,
    val cavityCount: Long,
    val stdCycleTimeSec: BigDecimal,
)
