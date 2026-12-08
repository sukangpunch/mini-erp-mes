package com.minierp.core.mes.scheduling.dto.internal

import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 작업일 하나에 잡은 작업지시의 자리.
 *
 * @param startAt 셋업이 있으면 셋업을 시작하는 시각
 * @param endAt 생산이 끝나는 시각. 자정을 넘길 수 있지만 작업일의 끝(다음 날 06시)을 넘지 않는다
 */
data class WorkOrderSlotDto(
    val workDate: LocalDate,
    val startAt: LocalDateTime,
    val endAt: LocalDateTime,
    val qty: Long,
)
