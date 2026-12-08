package com.minierp.core.mes.production.event

import com.minierp.core.mes.production.domain.EquipmentStatus
import java.time.LocalDateTime

/** 설비의 지금 상태가 바뀌었다. 공장 화면에 보내는 쪽이 커밋 뒤에 듣는다(SCR-02). */
data class EquipmentStatusChangedEvent(
    val equipmentId: Long,
    val status: EquipmentStatus,
    val startedAt: LocalDateTime,
    val reason: String?,
)
