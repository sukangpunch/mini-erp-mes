package com.minierp.core.mes.sse.facade

import com.minierp.core.global.stereotype.Facade
import com.minierp.core.master.domain.WorkDay
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.master.service.LineService
import com.minierp.core.mes.production.event.EquipmentStatusChangedEvent
import com.minierp.core.mes.production.event.ProductionRecalculatedEvent
import com.minierp.core.mes.production.service.EquipmentStatusLogService
import com.minierp.core.mes.sse.domain.StreamEvent
import com.minierp.core.mes.sse.dto.internal.StreamMessageDto
import com.minierp.core.mes.sse.dto.response.EquipmentProgressResponse
import com.minierp.core.mes.sse.dto.response.EquipmentSnapshotResponse
import com.minierp.core.mes.sse.dto.response.EquipmentStatusResponse
import com.minierp.core.mes.sse.dto.response.LineSnapshotResponse
import com.minierp.core.mes.sse.dto.response.ProgressSummaryResponse
import com.minierp.core.mes.sse.support.StreamBroadcaster
import com.minierp.core.mes.workorder.service.WorkOrderService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.runInterruptible
import java.time.Clock
import java.time.LocalDateTime

/** 공장 화면에 흘려보낼 것을 엮는다. 기준정보의 라인과 설비에 설비마다의 지금 상태와 진척을 얹는다. */
@Facade
class StreamFacade(
    private val equipmentService: EquipmentService,
    private val lineService: LineService,
    private val equipmentStatusLogService: EquipmentStatusLogService,
    private val workOrderService: WorkOrderService,

    private val streamBroadcaster: StreamBroadcaster,

    private val clock: Clock,
) {

    /**
     * 붙은 화면 하나가 받을 흐름. 지금 상태를 먼저 주고 이어서 바뀐 것을 준다(SCR-01).
     * 바뀐 것을 듣기 시작한 뒤에 지금 상태를 읽어, 읽는 사이에 바뀐 것도 놓치지 않는다(SCR-01-3).
     * 화면이 밀려 놓친 것이 생기면 흐름이 끝난다(SCR-08).
     */
    fun stream(): Flow<StreamMessageDto> = streamBroadcaster.subscribe {
        // DB 를 읽는 동안 코루틴의 스레드를 막지 않게 블로킹용 스레드로 넘긴다
        StreamMessageDto(StreamEvent.EQUIPMENT_SNAPSHOT, runInterruptible(Dispatchers.IO) { findSnapshot() })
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
            findProgress(LocalDateTime.now(clock)),
        )
    }

    // 작업지시가 없는 설비도 빠짐없이 설비 코드의 순서로 담는다. 새벽은 전날 작업일이다
    private fun findProgress(at: LocalDateTime): List<EquipmentProgressResponse> {
        val equipmentIdToProgress = workOrderService.findCurrentProgress(WorkDay.dateOf(at)).associateBy { it.equipmentId }
        return equipmentService.findAll().map { EquipmentProgressResponse.of(it.equipmentCode, equipmentIdToProgress[it.equipmentId]) }
    }

    /** 바뀐 지금 상태를 붙은 화면 모두에 보낸다(SCR-02). 상태를 적은 트랜잭션이 커밋된 뒤에 불린다. */
    fun publishStatus(event: EquipmentStatusChangedEvent) {
        val equipmentCode = equipmentService.findAll().first { it.equipmentId == event.equipmentId }.equipmentCode
        streamBroadcaster.publish(StreamMessageDto(StreamEvent.EQUIPMENT_STATUS, EquipmentStatusResponse.of(equipmentCode, event)))
    }

    /** 다시 센 실적으로 설비마다의 진척을 붙은 화면 모두에 보낸다(SCR-06-1). */
    fun publishProgress(event: ProductionRecalculatedEvent) {
        streamBroadcaster.publish(StreamMessageDto(StreamEvent.EQUIPMENT_PROGRESS, ProgressSummaryResponse(findProgress(event.recalculatedAt))))
    }
}
