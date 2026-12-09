package com.minierp.core.mes.workorder.dto.internal

import java.math.BigDecimal
import java.time.LocalDateTime

/** 설비에 잡혀 아직 돌지 않은 작업지시. 이어 붙인 것 뒤로 밀어 다시 나눠 잡을 때 쓴다. */
data class QueuedWorkOrderDto(
    val productionOrderId: Long,
    val moldId: Long,
    val plannedQty: Long,
    val plannedStartAt: LocalDateTime,
    val cavityCount: Long,
    val stdCycleTimeSec: BigDecimal,
)
