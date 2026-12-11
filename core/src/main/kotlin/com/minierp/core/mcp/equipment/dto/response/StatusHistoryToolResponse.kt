package com.minierp.core.mcp.equipment.dto.response

import com.minierp.core.mes.production.domain.EquipmentStatusLog
import java.time.LocalDateTime

/** 설비 상태 이력 도구의 답. 구간에 조금이라도 걸친 상태를 시작의 순서로 담는다. */
data class StatusHistoryToolResponse(
    val equipmentCode: String,
    val from: LocalDateTime,
    val to: LocalDateTime,
    val changes: List<StatusChangeToolResponse>,
) {
    companion object {
        fun of(
            equipmentCode: String,
            from: LocalDateTime,
            to: LocalDateTime,
            logs: List<EquipmentStatusLog>,
        ) = StatusHistoryToolResponse(
            equipmentCode = equipmentCode,
            from = from,
            to = to,
            changes = logs.map(StatusChangeToolResponse::from),
        )
    }
}
