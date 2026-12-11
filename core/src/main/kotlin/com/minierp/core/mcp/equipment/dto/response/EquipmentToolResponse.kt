package com.minierp.core.mcp.equipment.dto.response

import com.minierp.core.master.domain.Equipment
import com.minierp.core.mes.production.domain.EquipmentStatus
import com.minierp.core.mes.production.domain.EquipmentStatusLog
import com.minierp.core.mes.workorder.dto.internal.CurrentProgressDto
import java.time.LocalDateTime

/** 설비 하나의 지금 모습. 상태 기록이 없으면 상태가, 걸린 작업지시가 없으면 작업지시가 비어 있다. */
data class EquipmentToolResponse(
    val equipmentCode: String,
    val equipmentName: String,
    val status: EquipmentStatus?,
    val statusSince: LocalDateTime?,
    /** 멈춘 까닭. 멈추지 않았으면 비어 있다 */
    val reason: String?,
    val currentWorkOrder: CurrentWorkOrderToolResponse?,
) {
    companion object {
        fun of(
            equipment: Equipment,
            current: EquipmentStatusLog?,
            progress: CurrentProgressDto?,
        ) = EquipmentToolResponse(
            equipmentCode = equipment.equipmentCode,
            equipmentName = equipment.equipmentName,
            status = current?.status,
            statusSince = current?.startedAt,
            reason = current?.reason,
            currentWorkOrder = progress?.let(CurrentWorkOrderToolResponse::from),
        )
    }
}
