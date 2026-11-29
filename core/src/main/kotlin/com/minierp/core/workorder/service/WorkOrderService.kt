package com.minierp.core.workorder.service

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.workorder.domain.WorkOrder
import com.minierp.core.workorder.domain.WorkOrderStatus
import com.minierp.core.workorder.dto.internal.LastWorkOnEquipmentDto
import com.minierp.core.workorder.dto.internal.NewWorkOrderDto
import com.minierp.core.workorder.exception.WorkOrderErrorCode.MOLD_BOOKED_ON_OTHER_EQUIPMENT
import com.minierp.core.workorder.exception.WorkOrderErrorCode.MOLD_NOT_FOR_ITEM
import com.minierp.core.workorder.mapper.WorkOrderMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Service
class WorkOrderService(
    private val workOrderMapper: WorkOrderMapper,
) {

    /** 설비에 잡힌 마지막 작업지시. 설비가 언제 비는지와 어떤 금형이 올라가 있는지를 알려 준다. 없으면 null 이다. */
    @Transactional(readOnly = true)
    fun findLastOnEquipment(equipmentId: Long): LastWorkOnEquipmentDto? = workOrderMapper.findLastOnEquipment(equipmentId)

    /** 금형이 어느 설비에서든 마지막으로 풀리는 시각. 잡힌 작업지시가 없으면 null 이다. */
    @Transactional(readOnly = true)
    fun findMoldFreeAt(moldId: Long): LocalDateTime? = workOrderMapper.findLastEndAtByMoldId(moldId)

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
