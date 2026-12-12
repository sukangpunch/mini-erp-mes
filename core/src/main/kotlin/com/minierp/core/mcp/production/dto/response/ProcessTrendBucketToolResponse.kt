package com.minierp.core.mcp.production.dto.response

import com.minierp.core.mes.production.dto.internal.ProcessTrendBucketDto
import java.time.LocalDateTime

/** 공정값 추이의 칸 하나(start 이상 end 미만). shift 는 교대 칸일 때만 DAY 나 NIGHT 다. values 의 키는 공정값의 이름(moldTemp 등)이다. */
data class ProcessTrendBucketToolResponse(
    val start: LocalDateTime,
    val end: LocalDateTime,
    val shift: String?,
    val cycleCount: Long,
    val values: Map<String, ProcessStatToolResponse>,
) {
    companion object {
        fun from(bucket: ProcessTrendBucketDto) = ProcessTrendBucketToolResponse(
            start = bucket.start,
            end = bucket.end,
            shift = bucket.shift,
            cycleCount = bucket.cycleCount,
            values = bucket.values.entries.associate { (value, stat) -> value.key to ProcessStatToolResponse.from(stat) },
        )
    }
}
