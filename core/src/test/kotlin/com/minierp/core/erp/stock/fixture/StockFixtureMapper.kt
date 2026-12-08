package com.minierp.core.erp.stock.fixture

import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update

/** 재고의 준비 데이터를 넣고, 테스트가 결과를 확인하려고 읽는 테스트 전용 매퍼. 실제 매퍼의 SQL 은 XML 에 쓴다. */
@Mapper
interface StockFixtureMapper {

    @Insert(
        """
        INSERT INTO stock_balance (item_id, on_hand_qty, reserved_qty)
        VALUES (#{itemId}, #{onHandQty}, #{reservedQty})
        """,
    )
    fun insertStockBalance(
        itemId: Long,
        onHandQty: Long,
        reservedQty: Long,
    )

    @Select("SELECT on_hand_qty - reserved_qty FROM stock_balance WHERE item_id = #{itemId}")
    fun findAvailableQty(itemId: Long): Long?

    @Select("SELECT reserved_qty FROM stock_balance WHERE item_id = #{itemId}")
    fun findReservedQty(itemId: Long): Long?

    @Update("UPDATE stock_balance SET on_hand_qty = on_hand_qty - #{qty}, reserved_qty = reserved_qty - #{qty} WHERE item_id = #{itemId}")
    fun consumeReserved(
        itemId: Long,
        qty: Long,
    )

    @Update("UPDATE stock_reservation SET status = 'CONSUMED', closed_at = SYSTIMESTAMP WHERE item_id = #{itemId} AND status = 'ACTIVE'")
    fun markReservationsConsumed(itemId: Long)

    @Update("UPDATE stock_balance SET on_hand_qty = on_hand_qty - #{qty} WHERE item_id = #{itemId}")
    fun subtractOnHandQty(
        itemId: Long,
        qty: Long,
    )

    @Select("SELECT on_hand_qty FROM stock_balance WHERE item_id = #{itemId}")
    fun findOnHandQty(itemId: Long): Long?

    @Select(
        """
        SELECT i.item_code, sm.movement_type, sm.qty
        FROM stock_movement sm
        JOIN item i ON i.item_id = sm.item_id
        ORDER BY sm.movement_id
        """,
    )
    fun findMovements(): List<MovementRow>

    @Select(
        """
        SELECT so.order_no, sol.line_no, i.item_code, sr.qty, sr.source, sr.status
        FROM stock_reservation sr
        JOIN sales_order_line sol ON sol.sales_order_line_id = sr.sales_order_line_id
        JOIN sales_order so ON so.sales_order_id = sol.sales_order_id
        JOIN item i ON i.item_id = sr.item_id
        ORDER BY so.order_no, sol.line_no, i.item_code, sr.reservation_id
        """,
    )
    fun findReservations(): List<ReservationRow>

    @Select(
        """
        SELECT sol.sales_order_line_id
        FROM sales_order_line sol
        JOIN sales_order so ON so.sales_order_id = sol.sales_order_id
        WHERE so.order_no = #{orderNo}
          AND sol.line_no = #{lineNo}
        """,
    )
    fun findSalesOrderLineId(
        orderNo: String,
        lineNo: Long,
    ): Long
}
