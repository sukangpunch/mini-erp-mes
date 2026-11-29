package com.minierp.core.master.dto.internal

import java.math.BigDecimal

/** 쓸 수 있는 금형과 그것을 올릴 수 있는 설비의 조합 하나를 계획에 필요한 값과 함께 읽은 결과. */
data class MoldEquipmentOptionDto(
    val moldId: Long,
    val moldCode: String,
    val equipmentId: Long,
    val equipmentCode: String,
    val cavityCount: Long,
    val expectedYield: BigDecimal,
    val stdCycleTimeSec: BigDecimal,
)
