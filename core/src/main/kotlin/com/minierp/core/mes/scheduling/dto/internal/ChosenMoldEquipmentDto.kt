package com.minierp.core.mes.scheduling.dto.internal

import com.minierp.core.master.dto.internal.MoldEquipmentOptionDto
import java.time.LocalDateTime

/** 고른 금형과 설비의 조합, 그리고 그 조합이 시작할 수 있는 가장 이른 시각. */
data class ChosenMoldEquipmentDto(
    val option: MoldEquipmentOptionDto,
    val startAt: LocalDateTime,
    val needsSetup: Boolean,
)
