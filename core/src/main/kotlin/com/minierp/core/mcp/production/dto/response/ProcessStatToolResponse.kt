package com.minierp.core.mcp.production.dto.response

import com.minierp.core.mes.production.dto.internal.ProcessStatDto
import java.math.BigDecimal

/** 공정값 하나의 평균(소수 둘째 자리), 최소, 최대. 사이클이 없거나 그 값이 없는 설비(조립)면 비어 있다. */
data class ProcessStatToolResponse(
    val avg: BigDecimal?,
    val min: BigDecimal?,
    val max: BigDecimal?,
) {
    companion object {
        fun from(stat: ProcessStatDto) = ProcessStatToolResponse(stat.avg, stat.min, stat.max)
    }
}
