package com.minierp.core.stock.service

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.stock.domain.MovementType
import com.minierp.core.stock.domain.ReservationSource
import com.minierp.core.stock.domain.ReservationStatus
import com.minierp.core.stock.domain.StockMovement
import com.minierp.core.stock.domain.StockReservation
import com.minierp.core.stock.dto.internal.OverReservationDto
import com.minierp.core.stock.exception.StockErrorCode.CORRECTION_EXCEEDS_STOCK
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

    /** 생산한 양품을 재고에 넣고 생산 입고를 남긴다(RES-06). 그 수주 줄 몫의 예약은 matchProductionReservation 이 맞춘다. */
    @Transactional
    fun receiveProduction(
        itemId: Long,
        goodQty: Long,
        workOrderId: Long,
        receivedAt: LocalDateTime,
    ) {
        require(goodQty > 0) { "입고하는 양품은 0보다 커야 한다: $goodQty" }

        // 재고 이동과 현재고는 같은 트랜잭션에서 고친다
        insertProductionMovement(itemId, MovementType.PRODUCTION, goodQty, workOrderId, receivedAt)
        addOnHandQty(itemId, goodQty)
    }

    /**
     * 마감한 뒤에 늦게 온 기록으로 달라진 양품만큼 정정을 남기고 재고를 맞춘다(RES-08). 처음의 생산 입고는 그대로 둔다.
     * 장부를 실물에 맞추므로 다른 수주 줄 몫으로 잡힌 재고도 줄이고, 그러면 예약이 현재고를 넘는다(RES-08-6).
     * 창고에 그만큼이 없으면(이미 쓰였거나 출하됨) 업무 예외를 던진다. 이 수주 줄의 예약을 먼저 줄인 뒤에 부른다.
     */
    @Transactional
    fun adjustProduction(
        itemId: Long,
        diffQty: Long,
        workOrderId: Long,
        adjustedAt: LocalDateTime,
    ) {
        require(diffQty != 0L) { "정정하는 양은 0이 아니어야 한다" }

        if (diffQty > 0) {
            addOnHandQty(itemId, diffQty)
        } else if (stockMapper.subtractOnHandQtyIfEnough(itemId, -diffQty) == 0) {
            throw BusinessException(CORRECTION_EXCEEDS_STOCK, listOf("품목 $itemId, ${-diffQty}"))
        }
        insertProductionMovement(itemId, MovementType.ADJUSTMENT, diffQty, workOrderId, adjustedAt)
    }

    /**
     * 그 수주 줄의 그 품목을 생산해서 잡은 예약을 targetQty 에 맞춘다(RES-07, RES-08-4). 소비된 예약도 세고 풀린 것은 세지 않는다.
     * 모자라면 쓸 수 있는 재고에서 더 잡고, 넘치면 잡혀 있는 것을 최근 것부터 줄인다. 계획할 때 재고에서 잡은 예약은 건드리지 않는다.
     * 같은 수주 줄을 동시에 맞추지 않도록 부르는 쪽이 그 생산오더를 잠가 둔다.
     */
    @Transactional
    fun matchProductionReservation(
        salesOrderLineId: Long,
        itemId: Long,
        targetQty: Long,
        matchedAt: LocalDateTime,
    ) {
        val reservedQty = stockMapper.sumProductionReservedQty(salesOrderLineId, itemId) ?: 0
        if (targetQty > reservedQty) {
            reserveProduced(salesOrderLineId, itemId, targetQty - reservedQty, matchedAt)
        } else if (targetQty < reservedQty) {
            releaseProduced(salesOrderLineId, itemId, reservedQty - targetQty, matchedAt)
        }
    }

    /** 예약된 수가 현재고보다 많은 품목. 누구 몫을 줄일지는 사람이 정한다(RES-08-6). */
    @Transactional(readOnly = true)
    fun findOverReservations(): List<OverReservationDto> = stockMapper.findOverReservations()

    // 방금 넣은 양품에서 잡으므로 모자랄 수 없다. 모자라면 재고의 숫자가 이미 틀린 것이다
    private fun reserveProduced(
        salesOrderLineId: Long,
        itemId: Long,
        qty: Long,
        reservedAt: LocalDateTime,
    ) {
        check(stockMapper.updateReservedQtyIfAvailable(itemId, qty) == 1) { "생산한 양품을 예약하지 못했다: 품목 $itemId, $qty" }
        insertReservation(salesOrderLineId, itemId, ReservationSource.FROM_PRODUCTION, qty, reservedAt)
    }

    // 최근에 잡은 것부터 줄이고 다 줄인 줄은 푼다. 소비된 예약은 이미 출하되거나 조립에 쓰여 줄일 수 없다
    private fun releaseProduced(
        salesOrderLineId: Long,
        itemId: Long,
        qty: Long,
        releasedAt: LocalDateTime,
    ) {
        var remainingQty = qty
        for (reservation in stockMapper.findActiveProductionReservations(salesOrderLineId, itemId)) {
            if (remainingQty == 0L) break
            val cutQty = minOf(remainingQty, reservation.qty)
            if (cutQty == reservation.qty) {
                stockMapper.releaseReservation(reservation.reservationId, releasedAt)
            } else {
                stockMapper.updateReservationQty(reservation.reservationId, reservation.qty - cutQty)
            }
            remainingQty -= cutQty
        }
        if (remainingQty > 0) throw BusinessException(CORRECTION_EXCEEDS_STOCK, listOf("수주 줄 $salesOrderLineId, 품목 $itemId, $remainingQty"))
        stockMapper.subtractReservedQty(itemId, qty)
    }

    private fun insertProductionMovement(
        itemId: Long,
        movementType: MovementType,
        qty: Long,
        workOrderId: Long,
        occurredAt: LocalDateTime,
    ) {
        stockMapper.insertStockMovement(
            StockMovement(
                movementId = stockMapper.findNextStockMovementId(),
                itemId = itemId,
                lotId = null,
                movementType = movementType,
                qty = BigDecimal(qty),
                occurredAt = occurredAt,
                purchaseOrderId = null,
                chargeId = null,
                workOrderId = workOrderId,
                shipmentId = null,
            ),
        )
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
