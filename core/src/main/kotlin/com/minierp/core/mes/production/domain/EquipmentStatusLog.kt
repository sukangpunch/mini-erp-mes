package com.minierp.core.mes.production.domain

import com.minierp.core.global.domain.MirrorsTable
import java.time.LocalDateTime

/** 설비 상태의 구간. 시작부터 순번이 바로 뒤인 상태가 시작할 때까지다(COL-03). */
@MirrorsTable("equipment_status_log")
data class EquipmentStatusLog(
    val equipmentStatusLogId: Long,
    val equipmentId: Long,
    /** 설비마다 올라가는 상태 보고 번호. 설비와 함께 중복을 가린다 */
    val statusSeq: Long,
    val status: EquipmentStatus,
    val startedAt: LocalDateTime,
    /** 순번이 바로 뒤인 상태가 아직 오지 않았으면 비어 있다 */
    val endedAt: LocalDateTime?,
    /** 상태 메시지에 작업지시가 없어 비워 둔다(COL-06) */
    val workOrderId: Long?,
    val reason: String?,
)
