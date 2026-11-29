package com.minierp.core.stock.service

import com.minierp.core.stock.domain.ReservationSource
import com.minierp.core.stock.domain.ReservationStatus
import com.minierp.core.stock.domain.StockReservation
import com.minierp.core.stock.mapper.StockMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Service
class StockService(
    private val stockMapper: StockMapper,
) {

    /**
     * 창고에 있는 재고에서 qty 를 이 수주 줄 몫으로 잡는다. 전부 잡았으면 참, 쓸 수 있는 재고가 모자라 잡지 못했으면 거짓이다.
     * 있는 만큼만 잡지 않는다. 모자라면 아무것도 바뀌지 않는다.
     */
    @Transactional
    fun reserveFromStock(
        salesOrderLineId: Long,
        itemId: Long,
        qty: Long,
        reservedAt: LocalDateTime,
    ): Boolean {
        require(qty > 0) { "예약하는 수량은 0보다 커야 한다: $qty" }

        // 쓸 수 있는 재고 = 현재고 - 예약. 충분한지의 확인과 예약된 수를 늘리는 일을 한 문장이 한다
        if (stockMapper.updateReservedQtyIfAvailable(itemId, qty) == 0) {
            return false
        }

        // 현재고의 예약된 수는 ACTIVE 인 예약의 합이다. 늘린 만큼의 예약을 같은 트랜잭션에서 남긴다
        stockMapper.insertStockReservation(
            StockReservation(
                reservationId = stockMapper.findNextStockReservationId(),
                salesOrderLineId = salesOrderLineId,
                itemId = itemId,
                source = ReservationSource.FROM_STOCK,
                qty = qty,
                status = ReservationStatus.ACTIVE,
                reservedAt = reservedAt,
                closedAt = null,
            ),
        )

        return true
    }
}
