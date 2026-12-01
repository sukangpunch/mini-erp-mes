package com.minierp.core.stock.service

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.stock.domain.MovementType
import com.minierp.core.stock.domain.ReservationSource
import com.minierp.core.stock.domain.ReservationStatus
import com.minierp.core.stock.domain.StockMovement
import com.minierp.core.stock.domain.StockReservation
import com.minierp.core.stock.exception.StockErrorCode.RESERVATION_CONTENDED
import com.minierp.core.stock.mapper.StockMapper
import org.springframework.dao.DuplicateKeyException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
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
                insertReservation(salesOrderLineId, itemId, ReservationSource.FROM_STOCK, qty, reservedAt)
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
        source: ReservationSource,
        qty: Long,
        reservedAt: LocalDateTime,
    ) {
        stockMapper.insertStockReservation(
            StockReservation(
                reservationId = stockMapper.findNextStockReservationId(),
                salesOrderLineId = salesOrderLineId,
                itemId = itemId,
                source = source,
                qty = qty,
                status = ReservationStatus.ACTIVE,
                reservedAt = reservedAt,
                closedAt = null,
            ),
        )
    }

    /**
     * 생산한 양품을 재고에 넣고 생산 입고를 남긴다. 그 수주 줄 몫으로 필요 수량까지 예약하고 잡은 수량을 돌려준다(RES-06, RES-07).
     * 필요 수량에서 이미 생산해서 잡은 예약(소비된 것 포함)을 뺀 만큼까지만 잡는다. 남는 것은 다른 주문이 쓸 수 있다.
     * 같은 수주 줄의 예약을 동시에 잡지 않도록 부르는 쪽이 그 생산오더를 잠가 둔다.
     */
    @Transactional
    fun receiveProduction(
        itemId: Long,
        goodQty: Long,
        workOrderId: Long,
        salesOrderLineId: Long,
        requiredQty: Long,
        receivedAt: LocalDateTime,
    ): Long {
        require(goodQty > 0) { "입고하는 양품은 0보다 커야 한다: $goodQty" }

        // 재고 이동과 현재고는 같은 트랜잭션에서 고친다
        stockMapper.insertStockMovement(
            StockMovement(
                movementId = stockMapper.findNextStockMovementId(),
                itemId = itemId,
                lotId = null,
                movementType = MovementType.PRODUCTION,
                qty = BigDecimal(goodQty),
                occurredAt = receivedAt,
                purchaseOrderId = null,
                chargeId = null,
                workOrderId = workOrderId,
                shipmentId = null,
            ),
        )
        addOnHandQty(itemId, goodQty)

        val qty = minOf(goodQty, requiredQty - (stockMapper.sumProductionReservedQty(salesOrderLineId, itemId) ?: 0))
        if (qty <= 0) return 0
        // 방금 넣은 양품에서 잡으므로 모자랄 수 없다. 모자라면 재고의 숫자가 이미 틀린 것이다
        check(stockMapper.updateReservedQtyIfAvailable(itemId, qty) == 1) { "방금 넣은 양품을 예약하지 못했다: 품목 $itemId, $qty" }
        insertReservation(salesOrderLineId, itemId, ReservationSource.FROM_PRODUCTION, qty, receivedAt)
        return qty
    }

    // 처음 들어오는 품목이면 재고 줄을 다른 입고가 먼저 만들어 키가 부딪힐 수 있다. 그때는 이미 생긴 줄에 한 번 더 더한다
    private fun addOnHandQty(
        itemId: Long,
        qty: Long,
    ) {
        try {
            stockMapper.addOnHandQty(itemId, qty)
        } catch (e: DuplicateKeyException) {
            stockMapper.addOnHandQty(itemId, qty)
        }
    }

    companion object {
        private const val MAX_ATTEMPTS = 3
    }
}
