package com.minierp.core.master.dto.internal

import java.math.BigDecimal

/** 완제품에 들어가는 성형품과 완제품 하나에 드는 수. */
data class SemiComponentDto(
    val itemId: Long,
    val qtyPer: BigDecimal,
)
