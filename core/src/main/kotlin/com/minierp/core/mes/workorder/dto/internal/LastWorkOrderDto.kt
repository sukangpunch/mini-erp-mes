package com.minierp.core.mes.workorder.dto.internal

import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 끝나지 않은 생산오더의 마지막 작업지시. 모자란 것을 이어 붙일 설비와 금형, 그리고 남은 1시간을 셈할 값을 함께 담는다.
 *
 * @param requiredQty 생산오더의 필요 수량(양품)
 * @param stdCycleTimeSec 그 금형을 그 설비에 올렸을 때의 표준 사이클
 */
data class LastWorkOrderDto(
    val productionOrderId: Long,
    val orderNo: String,
    val lineNo: Long,
    val requiredQty: Long,
    val workOrderId: Long,
    val equipmentId: Long,
    val moldId: Long,
    val workDate: LocalDate,
    val status: WorkOrderStatus,
    val plannedQty: Long,
    val plannedStartAt: LocalDateTime,
    val plannedEndAt: LocalDateTime,
    val cavityCount: Long,
    val expectedYield: BigDecimal,
    val stdCycleTimeSec: BigDecimal,
)
