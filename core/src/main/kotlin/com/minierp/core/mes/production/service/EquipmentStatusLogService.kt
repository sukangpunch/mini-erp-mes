package com.minierp.core.mes.production.service

import com.minierp.core.mes.production.domain.EquipmentStatus
import com.minierp.core.mes.production.domain.EquipmentStatusLog
import com.minierp.core.mes.production.domain.RecordOutcome
import com.minierp.core.mes.production.event.EquipmentStatusChangedEvent
import com.minierp.core.mes.production.mapper.EquipmentStatusLogMapper
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Service
class EquipmentStatusLogService(
    private val equipmentStatusLogMapper: EquipmentStatusLogMapper,

    private val applicationEventPublisher: ApplicationEventPublisher,
) {

    /**
     * 설비가 보낸 상태 하나를 적는다. 상태는 시작부터 순번이 바로 뒤인 상태가 시작할 때까지의 구간이라,
     * 넣을 때 앞뒤 이웃을 보고 끝을 채운다. 어떤 순서로 와도 마지막 기록이 같다(COL-03).
     */
    @Transactional
    fun record(
        equipmentId: Long,
        statusSeq: Long,
        status: EquipmentStatus,
        startedAt: LocalDateTime,
        reason: String?,
    ): RecordOutcome {
        // 이 상태의 끝 = 순번이 바로 뒤인 상태의 시작. 뒤가 아직 안 왔으면 지금 상태라 비워 둔다
        val endedAt = equipmentStatusLogMapper.findStartedAtOfNext(equipmentId, statusSeq)
        val log = EquipmentStatusLog(
            equipmentStatusLogMapper.findNextEquipmentStatusLogId(), equipmentId, statusSeq, status, startedAt, endedAt,
            workOrderId = null, reason,
        )

        if (equipmentStatusLogMapper.mergeEquipmentStatusLog(log) == 0) return compareWithExisting(log)

        // 순번이 바로 앞인 상태의 끝 = 이 상태의 시작. 앞의 상태가 늦게 온 뒤의 상태로 잠깐 길어져 있었으면 여기서 맞춰진다
        equipmentStatusLogMapper.updateEndedAtOfPrevious(equipmentId, statusSeq, startedAt)

        // 끝이 비어 있어야 이 설비의 지금 상태다. 늦게 온 옛 상태는 화면에 보내지 않는다(SCR-02)
        if (endedAt == null) applicationEventPublisher.publishEvent(EquipmentStatusChangedEvent(equipmentId, status, startedAt, reason))
        return RecordOutcome.RECORDED
    }

    /** 설비마다의 지금 상태. 상태 기록이 없는 설비는 빠진다. */
    @Transactional(readOnly = true)
    fun findCurrent(): List<EquipmentStatusLog> = equipmentStatusLogMapper.findCurrentStatuses()

    /** 그 설비의 상태 가운데 [from, to) 에 걸친 것. 순번의 순서다. */
    @Transactional(readOnly = true)
    fun findBetween(
        equipmentId: Long,
        from: LocalDateTime,
        to: LocalDateTime,
    ): List<EquipmentStatusLog> = equipmentStatusLogMapper.findBetween(equipmentId, from, to)

    // 이미 있는 줄의 끝은 메시지에 없는 값이라 견주지 않는다. 이웃도 고치지 않는다(처음 넣을 때 이미 고쳤다)
    private fun compareWithExisting(incoming: EquipmentStatusLog): RecordOutcome {
        val existing = checkNotNull(equipmentStatusLogMapper.findByStatusSeq(incoming.equipmentId, incoming.statusSeq)) {
            "넣지 않았는데 같은 순번의 상태가 없다: 설비 ${incoming.equipmentId}, 순번 ${incoming.statusSeq}"
        }
        val isSame = existing.status == incoming.status && existing.startedAt == incoming.startedAt && existing.reason == incoming.reason
        return if (isSame) RecordOutcome.DUPLICATE else RecordOutcome.CONFLICT
    }
}
