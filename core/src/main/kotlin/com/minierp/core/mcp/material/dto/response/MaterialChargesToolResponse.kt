package com.minierp.core.mcp.material.dto.response

import com.minierp.core.mes.material.dto.internal.MaterialChargeLineDto
import java.time.LocalDateTime

/** 자재 투입 도구의 답. 구간 안의 투입과 자재마다 구간 직전의 투입을 부은 시각의 순서로 담는다. */
data class MaterialChargesToolResponse(
    val equipmentCode: String,
    val from: LocalDateTime,
    val to: LocalDateTime,
    val charges: List<MaterialChargeToolResponse>,
) {
    companion object {
        fun of(
            equipmentCode: String,
            from: LocalDateTime,
            to: LocalDateTime,
            lines: List<MaterialChargeLineDto>,
        ) = MaterialChargesToolResponse(
            equipmentCode = equipmentCode,
            from = from,
            to = to,
            charges = lines.map(MaterialChargeToolResponse::from),
        )
    }
}
