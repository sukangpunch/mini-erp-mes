package com.minierp.core.erp.stock.domain

import com.minierp.core.global.domain.MirrorsTable
import java.time.LocalDateTime

/** 창고의 재고 일부를 수주 줄 하나의 몫으로 잡아 둔 것. */
@MirrorsTable("stock_reservation")
data class StockReservation(
    val reservationId: Long,
    val salesOrderLineId: Long,
    /** 완제품이거나 성형품 */
    val itemId: Long,
    val source: ReservationSource,
    val qty: Long,
    val status: ReservationStatus,
    val reservedAt: LocalDateTime,
    /** 출하되거나 풀린 시각. 잡혀 있는 동안은 비어 있다 */
    val closedAt: LocalDateTime?,
)
