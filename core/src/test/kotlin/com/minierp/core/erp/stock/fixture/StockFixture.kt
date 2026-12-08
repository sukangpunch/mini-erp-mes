package com.minierp.core.erp.stock.fixture

import org.springframework.stereotype.Component

/** 재고의 준비 데이터. 테스트마다 필요한 것을 스스로 만들어 넣고, 계획이 남긴 것을 읽어 확인한다. */
@Component
class StockFixture(
    private val mapper: StockFixtureMapper,
) {

    /** 창고에 있는 수(onHandQty)와 그 가운데 이미 다른 수주 줄 몫으로 잡힌 수(reservedQty)를 넣는다. */
    fun 재고(
        itemId: Long,
        onHandQty: Long,
        reservedQty: Long = 0,
    ) {
        mapper.insertStockBalance(itemId, onHandQty, reservedQty)
    }

    /** 현재고에서 예약을 뺀 수. 재고가 등록되지 않은 품목이면 null 이다. */
    fun 쓸_수_있는_재고(itemId: Long): Long? = mapper.findAvailableQty(itemId)

    fun 예약된_수(itemId: Long): Long? = mapper.findReservedQty(itemId)

    /** 조립이 잡아 둔 것을 qty 만큼 쓴 것처럼 현재고와 예약된 수를 줄이고 잡혀 있던 예약을 소비된 것으로 둔다. 조립 조각 전에 쓰는 흉내다. */
    fun 조립에_썼다(
        itemId: Long,
        qty: Long,
    ) {
        mapper.consumeReserved(itemId, qty)
        mapper.markReservationsConsumed(itemId)
    }

    /** 장부에는 있는데 창고에서 qty 만큼 사라진 것처럼 현재고만 줄인다. 예약은 그대로라 예약이 현재고를 넘는다. */
    fun 창고에서_사라졌다(
        itemId: Long,
        qty: Long,
    ) {
        mapper.subtractOnHandQty(itemId, qty)
    }

    /** 창고에 있는 수. 재고가 등록되지 않은 품목이면 null 이다. */
    fun 현재고(itemId: Long): Long? = mapper.findOnHandQty(itemId)

    /** 재고 이동 전부. 적힌 순서다. */
    fun 이동들(): List<MovementRow> = mapper.findMovements()

    /** 예약 전부. 수주번호, 줄 번호, 품목 코드, 잡은 순서다. */
    fun 예약들(): List<ReservationRow> = mapper.findReservations()

    fun 수주_줄의_번호(
        orderNo: String,
        lineNo: Long = 1,
    ): Long = mapper.findSalesOrderLineId(orderNo, lineNo)
}
