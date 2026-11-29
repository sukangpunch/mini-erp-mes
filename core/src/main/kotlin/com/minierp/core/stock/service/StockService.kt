package com.minierp.core.stock.service

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.stock.domain.ReservationSource
import com.minierp.core.stock.domain.ReservationStatus
import com.minierp.core.stock.domain.StockReservation
import com.minierp.core.stock.exception.StockErrorCode.RESERVATION_CONTENDED
import com.minierp.core.stock.mapper.StockMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.RoundingMode
import java.time.LocalDateTime

@Service
class StockService(
    private val stockMapper: StockMapper,
) {

    /**
     * 창고에 있는 재고에서 wantedQty 까지, 있는 만큼을 이 수주 줄 몫으로 잡는다. 잡은 수량을 돌려준다.
     * 쓸 수 있는 재고가 없으면 0 이고 아무것도 바뀌지 않는다.
     */
    @Transactional
    fun reserveUpTo(
        salesOrderLineId: Long,
        itemId: Long,
        wantedQty: Long,
        reservedAt: LocalDateTime,
    ): Long {
        require(wantedQty > 0) { "예약하려는 수량은 0보다 커야 한다: $wantedQty" }

        repeat(MAX_ATTEMPTS) {
            val qty = minOf(wantedQty, findAvailableQty(itemId))
            if (qty == 0L) return 0

            // 읽은 값을 믿지 않는다. 충분한지의 확인과 예약된 수를 늘리는 일은 한 문장이 한다
            if (stockMapper.updateReservedQtyIfAvailable(itemId, qty) == 1) {
                insertReservation(salesOrderLineId, itemId, qty, reservedAt)
                return qty
            }
            // 읽은 뒤에 다른 예약이 재고를 가져갔다. 다시 읽어 남은 만큼으로 한다
        }
        // 업무 오류로 알려 계획이 이 수주 줄만 건너뛰게 한다
        throw BusinessException(RESERVATION_CONTENDED, listOf("품목 $itemId"))
    }

    // 낱개로 세는 품목만 예약한다. 소수가 있으면 버린다
    private fun findAvailableQty(itemId: Long): Long =
        stockMapper.findAvailableQty(itemId)?.setScale(0, RoundingMode.FLOOR)?.longValueExact()?.coerceAtLeast(0) ?: 0

    // 현재고의 예약된 수는 ACTIVE 인 예약의 합이다. 늘린 만큼의 예약을 같은 트랜잭션에서 남긴다
    private fun insertReservation(
        salesOrderLineId: Long,
        itemId: Long,
        qty: Long,
        reservedAt: LocalDateTime,
    ) {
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
    }

    companion object {
        private const val MAX_ATTEMPTS = 3
    }
}
