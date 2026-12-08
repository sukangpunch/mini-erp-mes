package com.minierp.core.mes.scheduling.dto.internal

import java.math.BigDecimal
import java.time.LocalDateTime

/**
 * 수주 줄 하나를 만들 수 있는 금형과 설비의 조합 하나.
 *
 * @param startAt 이 조합이 시작할 수 있는 가장 이른 시각
 * @param needsSetup 설비의 직전 작업지시와 금형이 달라 금형을 바꿔 끼워야 하는가
 */
data class MoldEquipmentCandidateDto(
    val moldCode: String,
    val equipmentCode: String,
    val startAt: LocalDateTime,
    val needsSetup: Boolean,
    val expectedYield: BigDecimal,
    val cycleTimeSec: BigDecimal,
)
