package com.minierp.core.mes.production.policy

import java.math.BigDecimal
import java.math.RoundingMode

/** 조립이 쓴 성형품의 수. 불량 난 조립품도 성형품을 썼으므로 양품이 아니라 만든 수량으로 센다(ASM-01). */
object SemiQtyCalculator {

    /** 성형품의 수 = 만든 수량 × 완제품 하나에 드는 성형품의 수를 올림. */
    fun calculate(
        producedQty: Long,
        qtyPer: BigDecimal,
    ): Long {
        require(producedQty >= 0) { "만든 수량은 0 이상이어야 한다: $producedQty" }
        require(qtyPer > BigDecimal.ZERO) { "BOM 수량은 0보다 커야 한다: $qtyPer" }

        return qtyPer.multiply(BigDecimal.valueOf(producedQty)).setScale(0, RoundingMode.CEILING).longValueExact()
    }
}
