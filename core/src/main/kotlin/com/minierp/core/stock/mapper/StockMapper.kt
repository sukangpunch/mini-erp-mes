package com.minierp.core.stock.mapper

import com.minierp.core.stock.domain.StockReservation
import org.apache.ibatis.annotations.Mapper
import java.math.BigDecimal

@Mapper
interface StockMapper {

    /** 쓸 수 있는 재고 = 현재고 - 예약. 재고가 등록되지 않은 품목이면 null 이다. */
    fun findAvailableQty(itemId: Long): BigDecimal?

    /** 쓸 수 있는 재고가 qty 이상일 때만 예약된 수를 늘린다. 고친 줄 수(1 또는 0)를 돌려준다. 있는 만큼만 잡지는 않는다. */
    fun updateReservedQtyIfAvailable(
        itemId: Long,
        qty: Long,
    ): Int

    /** 예약의 번호를 시퀀스에서 먼저 받는다. */
    fun findNextStockReservationId(): Long

    fun insertStockReservation(reservation: StockReservation)
}
