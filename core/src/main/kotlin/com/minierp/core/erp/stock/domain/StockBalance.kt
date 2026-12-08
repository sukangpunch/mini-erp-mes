package com.minierp.core.erp.stock.domain

import com.minierp.core.global.domain.MirrorsTable
import java.math.BigDecimal

/**
 * 품목마다의 현재고. 쓸 수 있는 재고는 창고에 있는 수에서 예약된 수를 뺀 것이다.
 * 원자재는 무게로 달아서 소수가 있다. 완제품과 성형품은 개수라 정수만 들어간다.
 */
@MirrorsTable("stock_balance")
data class StockBalance(
    val itemId: Long,
    /** 창고에 있는 수 */
    val onHandQty: BigDecimal,
    /** ACTIVE 인 예약의 합. 예약을 잡고 풀 때 함께 고친다 */
    val reservedQty: BigDecimal,
)
