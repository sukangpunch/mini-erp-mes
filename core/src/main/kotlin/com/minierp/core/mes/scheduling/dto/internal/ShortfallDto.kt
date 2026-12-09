package com.minierp.core.mes.scheduling.dto.internal

import java.math.BigDecimal

/**
 * 양품이 모자라 이어 붙일 생산오더. 마지막 작업지시와 같은 설비와 금형으로 붙인다.
 *
 * @param appendQty 붙일 지시 수량. 칸 수의 배수다
 */
data class ShortfallDto(
    val productionOrderId: Long,
    val orderNo: String,
    val lineNo: Long,
    val equipmentId: Long,
    val moldId: Long,
    val cavityCount: Long,
    val stdCycleTimeSec: BigDecimal,
    val appendQty: Long,
)
