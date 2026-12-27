package com.minierp.core.mes.material.dto.internal

import java.math.BigDecimal
import java.time.LocalDateTime

/** 자재 투입 하나와 그 LOT, 자재, 입고. 입고 기록 없는 LOT 면 공급사와 입고 시각이 비어 있다(MCH-04). */
data class MaterialChargeLineDto(
    val chargedAt: LocalDateTime,
    val chargeSeq: Long,
    val itemCode: String,
    val itemName: String,
    val lotNo: String,
    val qty: BigDecimal,
    val supplierName: String?,
    val receivedAt: LocalDateTime?,
    /** 구간 시작 전에 부은 것. 자재마다 마지막 하나다(MCH-03) */
    val beforeRange: Boolean,
)
