package com.minierp.core.mes.material.fixture

import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Select
import java.math.BigDecimal
import java.time.LocalDateTime

/** 수집기가 남긴 자재 LOT 와 투입을 읽고, 입고된 LOT 를 직접 넣는 테스트 전용 매퍼. */
@Mapper
interface MaterialFixtureMapper {

    @Select(
        """
        SELECT ml.lot_no, ml.item_id, ml.purchase_order_id, ml.received_at, ml.received_qty, ml.remaining_qty
        FROM material_lot ml
        ORDER BY ml.lot_no
        """,
    )
    fun findLots(): List<LotRow>

    @Select(
        """
        SELECT mc.equipment_id, mc.charge_seq, ml.lot_no, mc.qty, mc.charged_at
        FROM material_charge mc
        JOIN material_lot ml ON ml.lot_id = mc.lot_id
        ORDER BY mc.equipment_id, mc.charge_seq
        """,
    )
    fun findCharges(): List<ChargeRow>

    @Select("SELECT ml.lot_id FROM material_lot ml WHERE ml.lot_no = #{lotNo}")
    fun findLotId(lotNo: String): Long

    @Insert(
        """
        INSERT INTO material_lot (lot_id, lot_no, item_id, purchase_order_id, received_at, received_qty, remaining_qty)
        VALUES (seq_material_lot.NEXTVAL, #{lotNo}, #{itemId}, NULL, NULL, NULL, NULL)
        """,
    )
    fun insertUnreceivedLot(
        lotNo: String,
        itemId: Long,
    )

    @Insert(
        """
        INSERT INTO material_charge (charge_id, equipment_id, charge_seq, lot_id, qty, charged_at)
        SELECT seq_material_charge.NEXTVAL, #{equipmentId}, #{chargeSeq}, ml.lot_id, #{qty}, #{chargedAt}
        FROM material_lot ml
        WHERE ml.lot_no = #{lotNo}
        """,
    )
    fun insertCharge(
        equipmentId: Long,
        chargeSeq: Long,
        lotNo: String,
        qty: BigDecimal,
        chargedAt: LocalDateTime,
    )
}

data class LotRow(
    val lotNo: String,
    val itemId: Long,
    val purchaseOrderId: Long?,
    val receivedAt: LocalDateTime?,
    val receivedQty: BigDecimal?,
    val remainingQty: BigDecimal?,
)

data class ChargeRow(
    val equipmentId: Long,
    val chargeSeq: Long,
    val lotNo: String,
    val qty: BigDecimal,
    val chargedAt: LocalDateTime,
)
