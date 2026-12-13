package com.minierp.core.mes.production.dto.internal

import com.minierp.core.mes.production.domain.ProcessValue
import java.time.LocalDateTime

/** 공정값 추이의 칸 하나(start 이상 end 미만). shift 는 교대 칸일 때만 DAY 나 NIGHT 다. values 는 고른 공정값만 정해진 순서로 담는다. */
data class ProcessTrendBucketDto(
    val start: LocalDateTime,
    val end: LocalDateTime,
    val shift: String?,
    val cycleCount: Long,
    val values: Map<ProcessValue, ProcessStatDto>,
)
