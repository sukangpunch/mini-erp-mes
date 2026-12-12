package com.minierp.core.mcp.production.dto.response

import com.minierp.core.mes.production.dto.internal.ProcessTrendTotalDto

/** 공정값 추이의 기간 전체. 평균은 모든 사이클의 평균이라 칸과 견줘 평소와 다른 칸을 찾는 기준이 된다. */
data class ProcessTrendTotalToolResponse(
    val cycleCount: Long,
    val values: Map<String, ProcessStatToolResponse>,
) {
    companion object {
        fun from(total: ProcessTrendTotalDto) = ProcessTrendTotalToolResponse(
            cycleCount = total.cycleCount,
            values = total.values.entries.associate { (value, stat) -> value.key to ProcessStatToolResponse.from(stat) },
        )
    }
}
