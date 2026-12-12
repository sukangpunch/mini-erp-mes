package com.minierp.core.mes.workorder.service

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.mes.workorder.domain.WorkOrder
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.dto.internal.CurrentProgressDto
import com.minierp.core.mes.workorder.dto.internal.LastWorkOnEquipmentDto
import com.minierp.core.mes.workorder.dto.internal.LastWorkOrderDto
import com.minierp.core.mes.workorder.dto.internal.QueuedWorkOrderDto
import com.minierp.core.mes.workorder.dto.internal.NewWorkOrderDto
import com.minierp.core.mes.workorder.dto.internal.UnfinishedWorkOrderDto
import com.minierp.core.mes.workorder.dto.internal.WorkOrderKeyDto
import com.minierp.core.mes.workorder.dto.internal.WorkOrderProgressDto
import com.minierp.core.mes.workorder.dto.response.WorkOrderPageResponse
import com.minierp.core.mes.workorder.dto.response.WorkOrderSummaryResponse
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.MOLD_BOOKED_ON_OTHER_EQUIPMENT
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.MOLD_NOT_FOR_ITEM
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.WORK_ORDER_NOT_FOUND
import com.minierp.core.mes.workorder.mapper.WorkOrderMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Service
class WorkOrderService(
    private val workOrderMapper: WorkOrderMapper,
) {

    /** 작업지시 목록의 한 쪽. 시작이 늦은 것부터. */
    @Transactional(readOnly = true)
    fun getPage(
        page: Int,
        size: Int,
    ): WorkOrderPageResponse = WorkOrderPageResponse(
        items = workOrderMapper.findSummaries(page.toLong() * size, size).map(WorkOrderSummaryResponse::from),
        page = page,
        size = size,
        total = workOrderMapper.countWorkOrders(),
    )

    /** 그 설비에 잡힌 작업지시의 줄 번호. 설비가 보낸 사이클은 번호로 작업지시를 가리킨다. 없거나 다른 설비의 것이면 null 이다. */
    @Transactional(readOnly = true)
    fun findIdOnEquipment(
        workOrderNo: String,
        equipmentId: Long,
    ): Long? = workOrderMapper.findIdByWorkOrderNoAndEquipmentId(workOrderNo, equipmentId)

    /** 작업지시 번호로 찾은 줄 번호와 작업일. 없으면 null 이다. */
    @Transactional(readOnly = true)
    fun findKeyByNo(workOrderNo: String): WorkOrderKeyDto? = workOrderMapper.findKeyByWorkOrderNo(workOrderNo)

    /** 설비에 잡힌 마지막 작업지시. 설비가 언제 비는지와 어떤 금형이 올라가 있는지를 알려 준다. 없으면 null 이다. */
    @Transactional(readOnly = true)
    fun findLastOnEquipment(equipmentId: Long): LastWorkOnEquipmentDto? = workOrderMapper.findLastOnEquipment(equipmentId)

    /** 금형이 어느 설비에서든 마지막으로 풀리는 시각. 잡힌 작업지시가 없으면 null 이다. */
    @Transactional(readOnly = true)
    fun findMoldFreeAt(moldId: Long): LocalDateTime? = workOrderMapper.findLastEndAtByMoldId(moldId)

    /** 작업지시 하나를 잠그고 읽는다. 부른 쪽의 트랜잭션이 끝날 때까지 다른 곳에서 같은 작업지시를 잠그지 못하고 기다린다. */
    // 잠금은 트랜잭션이 끝나면 풀린다. 여기서 새로 열면 돌아가자마자 풀리므로, 부른 쪽에 트랜잭션이 없으면 실패하게 한다
    @Transactional(propagation = Propagation.MANDATORY)
    fun lock(workOrderId: Long): WorkOrder =
        workOrderMapper.findByIdForUpdate(workOrderId) ?: throw BusinessException(WORK_ORDER_NOT_FOUND, listOf("작업지시 $workOrderId"))

    /** 작업지시가 끝났는지. 없는 작업지시면 업무 예외를 던진다. */
    @Transactional(readOnly = true)
    fun isClosed(workOrderId: Long): Boolean {
        val status = workOrderMapper.findStatusById(workOrderId) ?: throw BusinessException(WORK_ORDER_NOT_FOUND, listOf("작업지시 $workOrderId"))
        return status == WorkOrderStatus.CLOSED
    }

    /** 설비에 내려갔거나 도는 중이고 작업일이 그날까지인 작업지시의 번호. */
    @Transactional(readOnly = true)
    fun findActiveIds(until: LocalDate): List<Long> = workOrderMapper.findActiveIdsUntil(until)

    /** 설비에 거는 끝나지 않은 작업지시 전부(PUB-02). */
    @Transactional(readOnly = true)
    fun findUnfinished(): List<UnfinishedWorkOrderDto> = workOrderMapper.findUnfinished()

    /** 설비마다 지금의 작업지시와 그 실적의 합(SCR-07). 작업일은 지금의 작업일이다. */
    @Transactional(readOnly = true)
    fun findCurrentProgress(workDate: LocalDate): List<CurrentProgressDto> = workOrderMapper.findCurrentProgress(workDate)

    /** 그 작업일의 작업지시와 교대별 실적의 합. 설비를 주면 그 설비의 것만이다. */
    @Transactional(readOnly = true)
    fun findProgressByWorkDate(
        workDate: LocalDate,
        equipmentId: Long?,
    ): List<WorkOrderProgressDto> = workOrderMapper.findProgressByWorkDate(workDate, equipmentId)

    /** 설비에 내려간 작업지시를 도는 중으로 바꾼다. 이미 도는 중이면 아무것도 하지 않는다. */
    @Transactional
    fun markRunning(workOrderId: Long) {
        workOrderMapper.updateStatus(workOrderId, WorkOrderStatus.RELEASED, WorkOrderStatus.RUNNING)
    }

    /** 작업지시를 끝낸다. 한 번도 돌지 못한 것은 설비에 내려간 상태에서 끝난다. 이미 끝났으면 아무것도 하지 않는다. */
    @Transactional
    fun close(workOrderId: Long) {
        if (workOrderMapper.updateStatus(workOrderId, WorkOrderStatus.RUNNING, WorkOrderStatus.CLOSED) == 0) {
            workOrderMapper.updateStatus(workOrderId, WorkOrderStatus.RELEASED, WorkOrderStatus.CLOSED)
        }
    }

    /** 생산오더의 작업지시 가운데 설비에 내려갔거나 도는 중인 것의 수. 0 이면 그 생산오더의 작업지시가 모두 끝났다. */
    @Transactional(readOnly = true)
    fun countOpen(productionOrderId: Long): Long = workOrderMapper.countOpenByProductionOrder(productionOrderId)

    /** 끝나지 않은 생산오더마다 마지막 작업지시. 작업일이 fromWorkDate 이후인 작업지시가 있는 생산오더는 빠진다. 끝나는 시각의 순서다. */
    @Transactional(readOnly = true)
    fun findLastOfUnfinishedProductionOrders(fromWorkDate: LocalDate): List<LastWorkOrderDto> =
        workOrderMapper.findLastOfUnfinishedProductionOrders(fromWorkDate)

    /** 그 설비에 작업일이 fromWorkDate 이후로 내려간 작업지시. 시작하는 시각의 순서다. */
    @Transactional(readOnly = true)
    fun findQueuedFrom(
        equipmentId: Long,
        fromWorkDate: LocalDate,
    ): List<QueuedWorkOrderDto> = workOrderMapper.findReleasedOnEquipmentFrom(equipmentId, fromWorkDate)

    /** 그 설비에 작업일이 fromWorkDate 이후로 내려간 작업지시를 취소하고 취소한 수를 돌려준다. 뒤로 밀어 새 번호로 다시 잡을 때 쓴다. */
    @Transactional
    fun cancelQueuedFrom(
        equipmentId: Long,
        fromWorkDate: LocalDate,
    ): Int = workOrderMapper.updateCancelledOnEquipmentFrom(equipmentId, fromWorkDate)

    /** 작업지시들을 만든다. 번호와 순번은 여기서 매긴다. */
    @Transactional
    fun create(newWorkOrders: List<NewWorkOrderDto>) {
        if (newWorkOrders.isEmpty()) return
        validateMolds(newWorkOrders)

        val workOrderIds = workOrderMapper.findNextWorkOrderIds(newWorkOrders.size).sorted()
        // 순번은 설비의 작업일마다 1부터다. 한 번에 넣는 것끼리도 이어서 매긴다
        val slotToNextSeqNo = mutableMapOf<Pair<Long, LocalDate>, Long>()

        val workOrders = newWorkOrders.mapIndexed { index, newWorkOrder ->
            val slot = newWorkOrder.equipmentId to newWorkOrder.workDate
            val seqNo = slotToNextSeqNo[slot] ?: ((workOrderMapper.findMaxSeqNo(newWorkOrder.equipmentId, newWorkOrder.workDate) ?: 0) + 1)
            slotToNextSeqNo[slot] = seqNo + 1

            WorkOrder(
                workOrderId = workOrderIds[index],
                workOrderNo = workOrderNoOf(newWorkOrder.workDate, workOrderIds[index]),
                productionOrderId = newWorkOrder.productionOrderId,
                equipmentId = newWorkOrder.equipmentId,
                moldId = newWorkOrder.moldId,
                workDate = newWorkOrder.workDate,
                seqNo = seqNo,
                plannedQty = newWorkOrder.plannedQty,
                plannedStartAt = newWorkOrder.plannedStartAt,
                plannedEndAt = newWorkOrder.plannedEndAt,
                status = WorkOrderStatus.RELEASED,
            )
        }
        workOrderMapper.insertWorkOrders(workOrders)
    }

    // DB 제약으로 막지 못하는 두 규칙을 넣기 전에 본다. 하나라도 어기면 아무것도 넣지 않는다
    private fun validateMolds(newWorkOrders: List<NewWorkOrderDto>) {
        newWorkOrders.map { it.productionOrderId to it.moldId }.distinct().forEach { (productionOrderId, moldId) ->
            if (workOrderMapper.countMoldsForProductionOrder(productionOrderId, moldId) == 0L) {
                throw BusinessException(MOLD_NOT_FOR_ITEM, listOf("생산오더 $productionOrderId, 금형 $moldId"))
            }
        }
        newWorkOrders.forEach {
            if (workOrderMapper.countMoldOverlapsOnOtherEquipment(it.moldId, it.equipmentId, it.plannedStartAt, it.plannedEndAt) > 0) {
                throw BusinessException(MOLD_BOOKED_ON_OTHER_EQUIPMENT, listOf("금형 ${it.moldId}, ${it.plannedStartAt} ~ ${it.plannedEndAt}"))
            }
        }
    }

    // 작업지시 번호 = WO-작업일-순번
    private fun workOrderNoOf(
        workDate: LocalDate,
        workOrderId: Long,
    ) = "$WORK_ORDER_NO_PREFIX-${workDate.format(WORK_ORDER_NO_DATE)}-${workOrderId.toString().padStart(WORK_ORDER_NO_SEQ_LENGTH, '0')}"

    companion object {
        private const val WORK_ORDER_NO_PREFIX = "WO"
        private const val WORK_ORDER_NO_SEQ_LENGTH = 6
        private val WORK_ORDER_NO_DATE: DateTimeFormatter = DateTimeFormatter.BASIC_ISO_DATE
    }
}
