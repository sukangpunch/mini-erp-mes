package com.minierp.core.mcp.equipment.dto.response

import com.minierp.core.mes.production.domain.EquipmentStatus
import com.minierp.core.mes.production.domain.EquipmentStatusLog
import java.time.LocalDateTime

/** 설비 상태의 구간 하나. 끝이 비어 있으면 지금 상태다. */
data class StatusChangeToolResponse(
    val status: EquipmentStatus,
    val startedAt: LocalDateTime,
    val endedAt: LocalDateTime?,
    /** 멈춘 까닭. 멈추지 않았으면 비어 있다 */
    val reason: String?,
) {
    companion object {
        fun from(log: EquipmentStatusLog) = StatusChangeToolResponse(
            status = log.status,
            startedAt = log.startedAt,
            endedAt = log.endedAt,
            reason = log.reason,
        )
    }
}
