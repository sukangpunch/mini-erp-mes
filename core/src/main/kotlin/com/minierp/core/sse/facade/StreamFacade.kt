package com.minierp.core.sse.facade

import com.minierp.core.global.stereotype.Facade
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.master.service.LineService
import com.minierp.core.production.event.EquipmentStatusChangedEvent
import com.minierp.core.production.service.EquipmentStatusLogService
import com.minierp.core.sse.domain.StreamEvent
import com.minierp.core.sse.dto.internal.StreamMessageDto
import com.minierp.core.sse.dto.response.EquipmentSnapshotResponse
import com.minierp.core.sse.dto.response.EquipmentStatusResponse
import com.minierp.core.sse.dto.response.LineSnapshotResponse
import com.minierp.core.sse.support.StreamBroadcaster
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.runInterruptible

/** 공장 화면에 흘려보낼 것을 엮는다. 기준정보의 라인과 설비에 설비마다의 지금 상태를 얹는다. */
@Facade
class StreamFacade(
    private val equipmentService: EquipmentService,
    private val lineService: LineService,
    private val equipmentStatusLogService: EquipmentStatusLogService,

    private val streamBroadcaster: StreamBroadcaster,
) {

    /**
     * 붙은 화면 하나가 받을 흐름. 지금 상태를 먼저 주고 이어서 바뀐 것을 준다(SCR-01).
     * 바뀐 것을 듣기 시작한 뒤에 지금 상태를 읽어, 읽는 사이에 바뀐 것도 놓치지 않는다(SCR-01-3).
     */
    fun stream(): Flow<StreamMessageDto> = streamBroadcaster.messages.onSubscription {
        // DB 를 읽는 동안 코루틴의 스레드를 막지 않게 블로킹용 스레드로 넘긴다
        emit(StreamMessageDto(StreamEvent.EQUIPMENT_SNAPSHOT, runInterruptible(Dispatchers.IO) { findSnapshot() }))
    }

    /** 바뀐 지금 상태를 붙은 화면 모두에 보낸다(SCR-02). 상태를 적은 트랜잭션이 커밋된 뒤에 불린다. */
    fun publishStatus(event: EquipmentStatusChangedEvent) {
        val equipmentCode = equipmentService.findAll().first { it.equipmentId == event.equipmentId }.equipmentCode
        streamBroadcaster.publish(StreamMessageDto(StreamEvent.EQUIPMENT_STATUS, EquipmentStatusResponse.of(equipmentCode, event)))
    }

    private fun findSnapshot(): EquipmentSnapshotResponse {
        val equipmentIdToCurrent = equipmentStatusLogService.findCurrent().associateBy { it.equipmentId }
        // 설비는 코드의 순서로 오므로 라인으로 묶어도 줄 안의 순서가 코드의 순서다(SCR-04)
        val lineIdToEquipment = equipmentService.findAll().groupBy { it.lineId }

        return EquipmentSnapshotResponse(
            lineService.findAll().map { line ->
                val equipment = lineIdToEquipment[line.lineId].orEmpty()
                LineSnapshotResponse(line.lineName, line.lineType, equipment.map { EquipmentStatusResponse.of(it.equipmentCode, equipmentIdToCurrent[it.equipmentId]) })
            },
        )
    }
}
