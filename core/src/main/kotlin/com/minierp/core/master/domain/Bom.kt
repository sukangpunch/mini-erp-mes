package com.minierp.core.master.domain

import com.minierp.core.global.domain.MirrorsTable
import java.math.BigDecimal

/** 상위 품목 하나에 하위 품목이 얼마나 들어가는가. */
@MirrorsTable("bom")
data class Bom(
    val parentItemId: Long,
    val childItemId: Long,
    val qtyPer: BigDecimal,
)
