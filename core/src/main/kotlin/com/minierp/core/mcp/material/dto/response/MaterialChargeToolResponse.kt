package com.minierp.core.mcp.material.dto.response

import com.minierp.core.mes.material.dto.internal.MaterialChargeLineDto
import java.math.BigDecimal
import java.time.LocalDateTime

/** 자재 투입 하나. 입고 기록 없는 LOT 면 received 가 false 이고 공급사와 입고 시각이 비어 있다(MCH-04). */
data class MaterialChargeToolResponse(
    val chargedAt: LocalDateTime,
    val chargeSeq: Long,
    val materialCode: String,
    val materialName: String,
    val lotNo: String,
    val kg: BigDecimal,
    /** 구간 시작 전에 부은 것. 구간이 시작될 때 호퍼에 들어 있던 LOT 다(MCH-03) */
    val beforeRange: Boolean,
    val received: Boolean,
    val supplierName: String?,
    val receivedAt: LocalDateTime?,
) {
    companion object {
        fun from(line: MaterialChargeLineDto) = MaterialChargeToolResponse(
            chargedAt = line.chargedAt,
            chargeSeq = line.chargeSeq,
            materialCode = line.itemCode,
            materialName = line.itemName,
            lotNo = line.lotNo,
            kg = line.qty,
            beforeRange = line.beforeRange,
            received = line.receivedAt != null,
            supplierName = line.supplierName,
            receivedAt = line.receivedAt,
        )
    }
}
