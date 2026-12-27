package com.minierp.core.mes.material.fixture

import org.springframework.stereotype.Component
import java.math.BigDecimal
import java.time.LocalDateTime

/** 자재 LOT 와 투입의 준비 데이터. 지우는 것은 MasterFixture.계획과_기준정보를_지운다 가 맡는다. */
@Component
class MaterialFixture(
    private val mapper: MaterialFixtureMapper,
) {

    /** 자재 LOT 전부. LOT 번호의 순서다. */
    fun LOT들(): List<LotRow> = mapper.findLots()

    /** 자재 투입 전부. 설비와 투입 순번의 순서다. */
    fun 투입들(): List<ChargeRow> = mapper.findCharges()

    /** LOT 번호의 lot_id. */
    fun LOT_번호(lotNo: String): Long = mapper.findLotId(lotNo)

    /** 투입 보고로 처음 본 것처럼 입고 기록 없는 LOT 를 넣는다. */
    fun 입고_기록_없는_LOT(
        lotNo: String,
        itemId: Long,
    ) {
        mapper.insertUnreceivedLot(lotNo, itemId)
    }

    /** 설비가 보낸 것처럼 투입 하나를 넣는다. LOT 는 먼저 넣어 둔다. */
    fun 투입(
        equipmentId: Long,
        chargeSeq: Long,
        lotNo: String,
        kg: String,
        chargedAt: LocalDateTime,
    ) {
        mapper.insertCharge(equipmentId, chargeSeq, lotNo, BigDecimal(kg), chargedAt)
    }
}
