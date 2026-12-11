package com.minierp.core.erp.stock.service

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.erp.stock.domain.MovementType
import com.minierp.core.erp.stock.domain.ReservationSource
import com.minierp.core.erp.stock.domain.ReservationStatus
import com.minierp.core.erp.stock.domain.StockMovement
import com.minierp.core.erp.stock.domain.StockReservation
import com.minierp.core.erp.stock.dto.internal.ItemStockDto
import com.minierp.core.erp.stock.dto.internal.OverReservationDto
import com.minierp.core.erp.stock.dto.response.ProductStockResponse
import com.minierp.core.erp.stock.exception.StockErrorCode.CORRECTION_EXCEEDS_STOCK
import com.minierp.core.erp.stock.exception.StockErrorCode.RESERVATION_CONTENDED
import com.minierp.core.erp.stock.exception.StockErrorCode.SEMI_STOCK_SHORT
import com.minierp.core.erp.stock.exception.StockErrorCode.SHIPMENT_EXCEEDS_STOCK
import com.minierp.core.erp.stock.mapper.StockMapper
import org.springframework.dao.DuplicateKeyException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDateTime

@Service
class StockService(
    private val stockMapper: StockMapper,
) {

    /** 재고 표. 완제품 먼저 품목 코드 순이고, 순서는 SQL 이 정한다(INV-02). */
    @Transactional(readOnly = true)
    fun getProductStocks(): List<ProductStockResponse> = stockMapper.findProductStocks().map(ProductStockResponse::from)

    /** 품목 하나의 재고와 최근 이동. 재고의 줄이 없으면 창고에 있는 수와 예약된 수가 0 이다. */
    @Transactional(readOnly = true)
    fun getItemStock(itemId: Long): ItemStockDto {
        val balance = stockMapper.findStockBalance(itemId)
        return ItemStockDto(
            onHandQty = balance?.onHandQty ?: BigDecimal.ZERO,
            reservedQty = balance?.reservedQty ?: BigDecimal.ZERO,
            recentMovements = stockMapper.findRecentMovements(itemId, RECENT_MOVEMENT_LIMIT),
        )
    }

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

    // 현재고의 예약된 수는 잡아 둔(ACTIVE) 예약의 합이다. 잡아 둔 예약을 넣을 때는 부르는 쪽이 같은 트랜잭션에서 예약된 수를 늘린다
    private fun insertReservation(
        salesOrderLineId: Long,
        itemId: Long,
        source: ReservationSource,
        qty: Long,
        reservedAt: LocalDateTime,
        status: ReservationStatus = ReservationStatus.ACTIVE,
        closedAt: LocalDateTime? = null,
    ) {
        stockMapper.insertStockReservation(
            StockReservation(
                reservationId = stockMapper.findNextStockReservationId(),
                salesOrderLineId = salesOrderLineId,
                itemId = itemId,
                source = source,
                qty = qty,
                status = status,
                reservedAt = reservedAt,
                closedAt = closedAt,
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
     * 창고에 그만큼이 없으면(이미 쓰였거나 출하됨) 업무 예외를 던지고, 부르는 쪽이 그 정정만 되돌린다(ASM-05). 이 수주 줄의 예약을 먼저 줄인 뒤에 부른다.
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

    /** 창고에 있는 수. 예약과 상관없다. 재고가 등록되지 않은 품목이면 0 이다. */
    @Transactional(readOnly = true)
    fun findOnHandQty(itemId: Long): Long =
        stockMapper.findOnHandQty(itemId)?.setScale(0, RoundingMode.FLOOR)?.longValueExact() ?: 0

    /**
     * 조립이 쓴 성형품을 창고에서 빼고 조립 사용을 남긴다(ASM-01). 그 수주 줄 몫으로 잡아 둔 성형품 예약을 쓴 만큼 소비한다(ASM-03).
     * 모자란지는 현재고로 본다. 다른 수주 줄 몫으로 잡힌 것까지 쓰면 예약이 현재고를 넘어 예약 초과로 드러난다.
     * 창고에 모자라면 업무 예외를 던진다. 사출의 기록이 아직 마감되지 않은 것이라 기다린다(ASM-02).
     */
    @Transactional
    fun consumeForAssembly(
        salesOrderLineId: Long,
        itemId: Long,
        qty: Long,
        workOrderId: Long,
        consumedAt: LocalDateTime,
    ) {
        useSemi(salesOrderLineId, itemId, qty, workOrderId, consumedAt, MovementType.CONSUMPTION)
    }

    /** 마감한 조립 실적에 늦게 온 사이클로 더 쓴 성형품을 정정으로 뺀다(ASM-04). 나머지는 consumeForAssembly 와 같다. */
    @Transactional
    fun adjustAssemblyConsumption(
        salesOrderLineId: Long,
        itemId: Long,
        qty: Long,
        workOrderId: Long,
        adjustedAt: LocalDateTime,
    ) {
        useSemi(salesOrderLineId, itemId, qty, workOrderId, adjustedAt, MovementType.ADJUSTMENT)
    }

    /**
     * 그 수주 줄의 그 품목을 잡아 둔 예약의 합. 보내기 전에 잠가 두어, 실적의 마감과 정정이 그사이에 예약을 바꾸지 못하게 한다.
     * 실적의 마감과 정정처럼 현재고 → 예약의 순서로 잠근다. 잠금은 부르는 쪽의 트랜잭션이 끝날 때 풀리므로 트랜잭션 안에서만 부른다.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    fun lockReservedQtyOf(
        salesOrderLineId: Long,
        itemId: Long,
    ): Long {
        stockMapper.findStockBalanceForUpdate(itemId)
        return stockMapper.findActiveReservationsForUpdate(salesOrderLineId, itemId).sumOf { it.qty }
    }

    /**
     * 수주 줄 몫의 완제품을 창고에서 내보내고 출하 이동을 남긴다. 그 수주 줄의 예약을 보낸 만큼 소비한다(SHIP-03).
     * 예약은 있는데 창고에 그만큼이 없으면 업무 예외를 던진다.
     */
    @Transactional
    fun ship(
        salesOrderLineId: Long,
        itemId: Long,
        qty: Long,
        shipmentId: Long,
        shippedAt: LocalDateTime,
    ) {
        require(qty > 0) { "보내는 수량은 0보다 커야 한다: $qty" }

        if (stockMapper.subtractOnHandQtyIfEnough(itemId, qty) == 0) {
            throw BusinessException(SHIPMENT_EXCEEDS_STOCK, listOf("품목 $itemId, $qty"))
        }
        stockMapper.insertStockMovement(
            StockMovement(
                movementId = stockMapper.findNextStockMovementId(),
                itemId = itemId,
                lotId = null,
                movementType = MovementType.SHIPMENT,
                qty = BigDecimal(-qty),
                occurredAt = shippedAt,
                purchaseOrderId = null,
                chargeId = null,
                workOrderId = null,
                shipmentId = shipmentId,
            ),
        )
        consumeReserved(salesOrderLineId, itemId, qty, shippedAt)
    }

    /** 예약된 수가 현재고보다 많은 품목. 누구 몫을 줄일지는 사람이 정한다(RES-08-6). */
    @Transactional(readOnly = true)
    fun findOverReservations(): List<OverReservationDto> = stockMapper.findOverReservations()

    // 쓸 수 있는 재고를 보지 않는다. 조립이 다른 주문 몫까지 써서 예약이 현재고를 넘었어도 만든 것은 그 수주 줄 몫이다(ASM-02-3)
    private fun reserveProduced(
        salesOrderLineId: Long,
        itemId: Long,
        qty: Long,
        reservedAt: LocalDateTime,
    ) {
        // 방금 넣은 양품의 재고 줄이 없으면 재고의 숫자가 이미 틀린 것이다
        check(stockMapper.updateReservedQtyAdd(itemId, qty) == 1) { "생산한 양품의 재고 줄이 없다: 품목 $itemId, $qty" }
        insertReservation(salesOrderLineId, itemId, ReservationSource.FROM_PRODUCTION, qty, reservedAt)
    }

    // 최근에 잡은 것부터 줄이고 다 줄인 줄은 푼다. 소비된 예약은 이미 출하되거나 조립에 쓰여 줄일 수 없다
    private fun releaseProduced(
        salesOrderLineId: Long,
        itemId: Long,
        qty: Long,
        releasedAt: LocalDateTime,
    ) {
        // 현재고의 줄을 먼저 잠근다. 조립이 성형품을 쓸 때도 현재고 → 예약의 순서로 잠가야 서로 기다리다 멈추지 않는다
        stockMapper.findStockBalanceForUpdate(itemId)

        var remainingQty = qty
        for (reservation in stockMapper.findActiveProductionReservationsForUpdate(salesOrderLineId, itemId)) {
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

    private fun useSemi(
        salesOrderLineId: Long,
        itemId: Long,
        qty: Long,
        workOrderId: Long,
        usedAt: LocalDateTime,
        movementType: MovementType,
    ) {
        require(qty > 0) { "쓰는 성형품은 0보다 커야 한다: $qty" }

        // 충분한지의 확인과 빼기를 한 문장이 한다. 두 조립이 같은 성형품을 동시에 마감해도 0 아래로 내려가지 않는다
        if (stockMapper.subtractOnHandQtyIfEnough(itemId, qty) == 0) {
            throw BusinessException(SEMI_STOCK_SHORT, listOf("품목 $itemId, $qty"))
        }
        insertProductionMovement(itemId, movementType, -qty, workOrderId, usedAt)
        consumeReserved(salesOrderLineId, itemId, qty, usedAt)
    }

    // 잡아 둔 예약을 쓸 순서대로 소비한다. 일부만 쓴 줄은 쓴 만큼의 소비 줄과 남은 만큼의 잡아 둠 줄로 나눠 합을 그대로 둔다
    private fun consumeReserved(
        salesOrderLineId: Long,
        itemId: Long,
        qty: Long,
        consumedAt: LocalDateTime,
    ) {
        var remainingQty = qty
        for (reservation in stockMapper.findActiveReservationsForUpdate(salesOrderLineId, itemId)) {
            if (remainingQty == 0L) break
            val usedQty = minOf(remainingQty, reservation.qty)
            if (usedQty == reservation.qty) {
                stockMapper.updateReservationConsumed(reservation.reservationId, consumedAt)
            } else {
                stockMapper.updateReservationQty(reservation.reservationId, reservation.qty - usedQty)
                insertReservation(salesOrderLineId, itemId, reservation.source, usedQty, reservation.reservedAt, ReservationStatus.CONSUMED, consumedAt)
            }
            remainingQty -= usedQty
        }
        // 예약보다 많이 쓴 나머지는 누구의 몫도 아닌 재고에서 쓴 것이다(ASM-03-2)
        val consumedReservedQty = qty - remainingQty
        if (consumedReservedQty > 0) stockMapper.subtractReservedQty(itemId, consumedReservedQty)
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

        // 에이전트가 한 번에 읽기 좋은 수. 더 오래된 이동은 기간을 정한 조회로 본다
        private const val RECENT_MOVEMENT_LIMIT = 20
    }
}
