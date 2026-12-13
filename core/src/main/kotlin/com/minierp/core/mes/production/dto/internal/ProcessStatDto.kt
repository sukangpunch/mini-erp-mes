package com.minierp.core.mes.production.dto.internal

import java.math.BigDecimal

/** 공정값 하나의 평균, 최소, 최대. 사이클이 없거나 그 값이 없는 사이클뿐이면 모두 비어 있다. */
data class ProcessStatDto(
    val avg: BigDecimal?,
    val min: BigDecimal?,
    val max: BigDecimal?,
)
