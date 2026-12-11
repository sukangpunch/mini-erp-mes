package com.minierp.core.erp.stock.mapper

import com.minierp.core.erp.stock.domain.StockBalance
import com.minierp.core.erp.stock.domain.StockMovement
import com.minierp.core.erp.stock.dto.internal.OverReservationDto
import com.minierp.core.erp.stock.dto.internal.ProductStockDto
import com.minierp.core.erp.stock.dto.internal.RecentMovementDto
import com.minierp.core.erp.stock.domain.StockReservation
import org.apache.ibatis.annotations.Mapper
import java.math.BigDecimal
import java.time.LocalDateTime

@Mapper
interface StockMapper {

    /** 완제품과 성형품의 모든 품목과 그 재고. 재고의 줄이 없으면 0 이다. 완제품 먼저 품목 코드 순이다. */
    fun findProductStocks(): List<ProductStockDto>

    /** 쓸 수 있는 재고 = 현재고 - 예약. 재고가 등록되지 않은 품목이면 null 이다. */
    fun findAvailableQty(itemId: Long): BigDecimal?

    /** 창고에 있는 수. 예약과 상관없다. 재고가 등록되지 않은 품목이면 null 이다. */
    fun findOnHandQty(itemId: Long): BigDecimal?

    /** 품목의 재고 줄을 잠그고 읽는다. 재고가 등록되지 않은 품목이면 null 이다. */
    fun findStockBalanceForUpdate(itemId: Long): StockBalance?

    /** 품목의 재고 줄을 잠그지 않고 읽는다. 재고가 등록되지 않은 품목이면 null 이다. */
    fun findStockBalance(itemId: Long): StockBalance?

    /** 품목의 재고 이동 가운데 늦은 것부터 limit 건. 원인은 작업지시 번호와 출하 번호로 붙인다. */
    fun findRecentMovements(
        itemId: Long,
        limit: Int,
    ): List<RecentMovementDto>

    /** 쓸 수 있는 재고가 qty 이상일 때만 예약된 수를 늘린다. 고친 줄 수(1 또는 0)를 돌려준다. 있는 만큼만 잡지는 않는다. */
    fun updateReservedQtyIfAvailable(
        itemId: Long,
        qty: Long,
    ): Int

    /** 예약된 수를 조건 없이 qty 만큼 늘린다. 생산한 것을 그 수주 줄 몫으로 잡을 때 쓴다. 고친 줄 수(1 또는 0)를 돌려준다. */
    fun updateReservedQtyAdd(
        itemId: Long,
        qty: Long,
    ): Int

    /** 예약의 번호를 시퀀스에서 먼저 받는다. */
    fun findNextStockReservationId(): Long

    fun insertStockReservation(reservation: StockReservation)

    /** 예약된 수가 현재고보다 많은 품목과 그 차이. 정정으로 실물이 줄었는데 다른 수주 줄 몫으로 잡힌 것이 있을 때 생긴다. */
    fun findOverReservations(): List<OverReservationDto>

    /** 재고 이동의 번호를 넣기 전에 먼저 받는다. */
    fun findNextStockMovementId(): Long

    fun insertStockMovement(movement: StockMovement)

    /** 창고에 있는 수를 qty 만큼 늘린다. 재고가 등록되지 않은 품목이면 예약 없이 새로 만든다. */
    fun addOnHandQty(
        itemId: Long,
        qty: Long,
    )

    /**
     * 창고에 있는 수가 qty 이상일 때만 줄인다. 고친 줄 수(1 또는 0)를 돌려준다.
     * 정정에 쓴다. 다른 수주 줄 몫으로 잡힌 재고도 실물이 없으면 줄인다(RES-08-6). 예약이 현재고를 넘을 수 있다.
     */
    fun subtractOnHandQtyIfEnough(
        itemId: Long,
        qty: Long,
    ): Int

    /** 예약된 수를 qty 만큼 줄인다. 예약의 줄을 풀거나 줄일 때 같은 트랜잭션에서 부른다. */
    fun subtractReservedQty(
        itemId: Long,
        qty: Long,
    )

    /**
     * 그 수주 줄의 그 품목을 생산해서 잡아 둔 예약 가운데 잡혀 있는 것. 최근에 잡은 것부터다.
     * 줄이려고 읽으므로 잠근다. 조립이 같은 예약을 쓰는 중이면 기다렸다가 쓰고 남은 수량을 읽는다.
     */
    fun findActiveProductionReservationsForUpdate(
        salesOrderLineId: Long,
        itemId: Long,
    ): List<StockReservation>

    /**
     * 그 수주 줄의 그 품목을 잡아 둔 예약 전부. 쓸 순서대로다: 재고에서 잡은 것을 먼저, 그다음 생산해서 잡은 것을 오래된 것부터.
     * 쓰려고 읽으므로 잠근다. 사출의 정정이 같은 예약을 줄이는 중이면 기다렸다가 줄어든 수량을 읽는다.
     */
    fun findActiveReservationsForUpdate(
        salesOrderLineId: Long,
        itemId: Long,
    ): List<StockReservation>

    /** 예약 하나를 소비된 것으로 바꾼다. 소비된 예약은 현재고의 예약된 수에 들지 않는다. */
    fun updateReservationConsumed(
        reservationId: Long,
        closedAt: LocalDateTime,
    )

    fun updateReservationQty(
        reservationId: Long,
        qty: Long,
    )

    /** 예약 하나를 푼다. 풀린 예약은 현재고의 예약된 수에 들지 않는다. */
    fun releaseReservation(
        reservationId: Long,
        closedAt: LocalDateTime,
    )

    /** 그 수주 줄의 그 품목을 생산해서 잡은 예약 가운데 풀리지 않은 것(잡혀 있거나 소비된 것)의 합. 없으면 null 이다. */
    fun sumProductionReservedQty(
        salesOrderLineId: Long,
        itemId: Long,
    ): Long?
}
