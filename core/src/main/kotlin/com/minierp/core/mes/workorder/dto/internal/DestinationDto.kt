package com.minierp.core.mes.workorder.dto.internal

import java.math.BigDecimal

/**
 * 옮겨 갈 설비.
 *
 * @param stdCycleTimeSec 그 설비에서의 금형의 표준 사이클 타임. 금형을 올릴 수 없는 설비면 비어 있다
 */
data class DestinationDto(
    val equipmentId: Long,
    val equipmentCode: String,
    val stdCycleTimeSec: BigDecimal?,
)
