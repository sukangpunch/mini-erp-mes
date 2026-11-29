package com.minierp.core.stock.mapper

import com.minierp.core.stock.domain.StockReservation
import org.apache.ibatis.annotations.Mapper

@Mapper
interface StockMapper {

    /**
     * 쓸 수 있는 재고가 qty 이상일 때만 예약된 수를 qty 만큼 늘린다. 고친 줄 수(1 또는 0)를 돌려준다.
     * 모자라면 아무것도 고치지 않는다. 있는 만큼만 잡는 일은 하지 않는다.
     *
     * 확인과 고치기를 한 문장에 둔다. 읽고 나서 쓰는 두 단계로 나누면 그 사이에 다른 예약이 끼어들 수 있다.
     */
    fun updateReservedQtyIfAvailable(
        itemId: Long,
        qty: Long,
    ): Int

    /** 예약의 번호를 시퀀스에서 먼저 받는다. */
    fun findNextStockReservationId(): Long

    fun insertStockReservation(reservation: StockReservation)
}
