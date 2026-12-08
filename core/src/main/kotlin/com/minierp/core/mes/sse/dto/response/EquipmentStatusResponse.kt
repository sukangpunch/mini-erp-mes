package com.minierp.core.mes.sse.dto.response

import com.minierp.core.mes.production.domain.EquipmentStatus
import com.minierp.core.mes.production.domain.EquipmentStatusLog
import com.minierp.core.mes.production.event.EquipmentStatusChangedEvent
import java.time.LocalDateTime

/** 설비 한 대의 지금 상태. 상태 기록이 없는 설비는 상태, 시작, 사유가 비어 있다(SCR-01-2). */
data class EquipmentStatusResponse(
    val code: String,
    val status: EquipmentStatus?,
    val since: LocalDateTime?,
    val reason: String?,
) {
    companion object {
        fun of(
            equipmentCode: String,
            current: EquipmentStatusLog?,
        ): EquipmentStatusResponse = EquipmentStatusResponse(equipmentCode, current?.status, current?.startedAt, current?.reason)

        fun of(
            equipmentCode: String,
            event: EquipmentStatusChangedEvent,
        ): EquipmentStatusResponse = EquipmentStatusResponse(equipmentCode, event.status, event.startedAt, event.reason)
    }
}
