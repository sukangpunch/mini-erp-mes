package com.minierp.core.erp.material.domain

import com.minierp.core.global.domain.MirrorsTable
import java.math.BigDecimal
import java.time.LocalDateTime

/** 한 번에 들어온 원자재 묶음. 추적의 단위. 입고 기록 없는 LOT 는 주문과 입고의 네 칸이 모두 비어 있다(COL-07). */
@MirrorsTable("material_lot")
data class MaterialLot(
    val lotId: Long,
    val lotNo: String,
    /** 원자재 */
    val itemId: Long,
    val purchaseOrderId: Long?,
    val receivedAt: LocalDateTime?,
    val receivedQty: BigDecimal?,
    /** 아직 붓지 않고 창고에 남은 양 */
    val remainingQty: BigDecimal?,
)
