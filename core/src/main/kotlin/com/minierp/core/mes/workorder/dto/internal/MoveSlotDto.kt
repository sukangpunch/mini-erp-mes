package com.minierp.core.mes.workorder.dto.internal

import java.time.LocalDateTime

/**
 * 옮긴 작업지시의 자리.
 *
 * @param startAt 셋업이 있으면 셋업을 시작하는 시각
 * @param fitsInWorkDay 끝이 작업일의 끝(다음 날 06시)을 넘지 않는가
 */
data class MoveSlotDto(
    val startAt: LocalDateTime,
    val endAt: LocalDateTime,
    val needsSetup: Boolean,
    val fitsInWorkDay: Boolean,
)
