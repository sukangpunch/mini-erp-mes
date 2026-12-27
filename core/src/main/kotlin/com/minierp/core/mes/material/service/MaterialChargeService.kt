package com.minierp.core.mes.material.service

import com.minierp.core.mes.material.domain.MaterialCharge
import com.minierp.core.mes.material.dto.internal.MaterialChargeLineDto
import com.minierp.core.mes.material.mapper.MaterialChargeMapper
import com.minierp.core.mes.production.domain.RecordOutcome
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.time.LocalDateTime

@Service
class MaterialChargeService(
    private val materialChargeMapper: MaterialChargeMapper,
) {

    /** 그 설비에 [from, to) 안에 부은 투입과 자재마다 구간 직전의 투입 하나. 부은 시각의 순서다(MCH-02, MCH-03). */
    @Transactional(readOnly = true)
    fun findLines(
        equipmentId: Long,
        from: LocalDateTime,
        to: LocalDateTime,
    ): List<MaterialChargeLineDto> =
        // 하루 넘게 붓지 않은 자재는 호퍼에 없다고 본다(MCH-03)
        materialChargeMapper.findMaterialChargeLines(equipmentId, from.minusHours(LOOKBACK_HOURS), from, to)

    /**
     * 설비가 보낸 투입 하나를 적는다. 같은 설비, 같은 순번이 이미 있으면 내용을 견줘 버리거나(COL-01) 부딪혔다고 알린다(COL-02).
     * 재고 이동은 쓰지 않는다. 입고가 생기는 #213 까지다(COL-08).
     */
    @Transactional
    fun record(
        equipmentId: Long,
        chargeSeq: Long,
        lotId: Long,
        qty: BigDecimal,
        chargedAt: LocalDateTime,
    ): RecordOutcome {
        val charge = MaterialCharge(materialChargeMapper.findNextMaterialChargeId(), equipmentId, chargeSeq, lotId, qty, chargedAt)
        if (materialChargeMapper.mergeMaterialCharge(charge) == 1) return RecordOutcome.RECORDED

        val existing = checkNotNull(materialChargeMapper.findMaterialChargeByChargeSeq(equipmentId, chargeSeq)) {
            "넣지 않았는데 같은 순번의 투입이 없다: 설비 $equipmentId, 순번 $chargeSeq"
        }
        return if (hasSameContent(existing, charge)) RecordOutcome.DUPLICATE else RecordOutcome.CONFLICT
    }

    // DB 는 25.000 을 25 로 돌려주므로 양은 자릿수를 빼고 값으로 견준다
    private fun hasSameContent(
        existing: MaterialCharge,
        incoming: MaterialCharge,
    ): Boolean = existing.lotId == incoming.lotId && existing.chargedAt == incoming.chargedAt && existing.qty.compareTo(incoming.qty) == 0

    companion object {
        private const val LOOKBACK_HOURS = 24L
    }
}
