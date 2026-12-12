package com.minierp.core.mes.workorder.mapper

import com.minierp.core.mes.workorder.domain.WorkOrder
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.dto.internal.CurrentProgressDto
import com.minierp.core.mes.workorder.dto.internal.LastWorkOnEquipmentDto
import com.minierp.core.mes.workorder.dto.internal.LastWorkOrderDto
import com.minierp.core.mes.workorder.dto.internal.QueuedWorkOrderDto
import com.minierp.core.mes.workorder.dto.internal.UnfinishedWorkOrderDto
import com.minierp.core.mes.workorder.dto.internal.WorkOrderKeyDto
import com.minierp.core.mes.workorder.dto.internal.WorkOrderProgressDto
import com.minierp.core.mes.workorder.dto.internal.WorkOrderSummaryDto
import org.apache.ibatis.annotations.Mapper
import java.time.LocalDate
import java.time.LocalDateTime

@Mapper
interface WorkOrderMapper {

    /** 작업지시 목록의 한 쪽. 시작이 늦은 것부터. */
    fun findSummaries(
        offset: Long,
        size: Int,
    ): List<WorkOrderSummaryDto>

    fun countWorkOrders(): Long

    /** 그 작업일의 작업지시와 교대별 실적의 합. 설비를 주면 그 설비의 것만이다. 설비 코드, 시작의 순서다. */
    fun findProgressByWorkDate(
        workDate: LocalDate,
        equipmentId: Long?,
    ): List<WorkOrderProgressDto>

    /** 그 설비에 잡힌 작업지시 번호(WO-20261124-17)의 줄 번호. 없거나 다른 설비에 잡혀 있으면 null 이다. */
    fun findIdByWorkOrderNoAndEquipmentId(
        workOrderNo: String,
        equipmentId: Long,
    ): Long?

    /** 작업지시 번호(WO-20261124-17)의 줄 번호와 작업일. 없으면 null 이다. */
    fun findKeyByWorkOrderNo(workOrderNo: String): WorkOrderKeyDto?

    /** 그 설비에 잡힌 작업지시 가운데 가장 늦게 끝나는 것. 취소된 것은 보지 않는다. 없으면 null 이다. */
    fun findLastOnEquipment(equipmentId: Long): LastWorkOnEquipmentDto?

    /** 그 금형이 어느 설비에 있든 가장 늦게 끝나는 시각. 취소된 것은 보지 않는다. 없으면 null 이다. */
    fun findLastEndAtByMoldId(moldId: Long): LocalDateTime?

    /** 금형이 그 생산오더의 품목을 만드는 금형이면 1, 아니면 0. */
    fun countMoldsForProductionOrder(
        productionOrderId: Long,
        moldId: Long,
    ): Long

    /** 그 금형이 startAt 부터 endAt 까지의 사이에 다른 설비에 잡혀 있는 작업지시의 수. 취소된 것은 세지 않는다. */
    fun countMoldOverlapsOnOtherEquipment(
        moldId: Long,
        equipmentId: Long,
        startAt: LocalDateTime,
        endAt: LocalDateTime,
    ): Long

    /** 작업지시 하나를 잠그고 읽는다. 잠금은 부른 쪽의 트랜잭션이 끝날 때 풀리고, 다른 트랜잭션이 잠가 두었으면 풀릴 때까지 기다린다. */
    fun findByIdForUpdate(workOrderId: Long): WorkOrder?

    /** 작업지시 하나의 상태를 잠그지 않고 읽는다. 없으면 null 이다. */
    fun findStatusById(workOrderId: Long): WorkOrderStatus?

    /** 설비에 내려갔거나 도는 중이고 작업일이 그날까지인 작업지시의 번호. 시작하는 시각의 순서다. */
    fun findActiveIdsUntil(workDate: LocalDate): List<Long>

    /** 설비에 내려갔거나 도는 중인 작업지시 전부. 설비, 시작하는 시각의 순서다. */
    fun findUnfinished(): List<UnfinishedWorkOrderDto>

    /** 설비마다 지금의 작업지시 하나와 그 실적의 합. 고를 것이 없는 설비는 오지 않는다. 설비 번호의 순서다. */
    fun findCurrentProgress(workDate: LocalDate): List<CurrentProgressDto>

    /** 지금 상태가 from 일 때만 to 로 바꾼다. 바꾼 줄 수(1 또는 0)를 돌려준다. */
    fun updateStatus(
        workOrderId: Long,
        from: WorkOrderStatus,
        to: WorkOrderStatus,
    ): Int

    /** 그 생산오더의 작업지시 가운데 설비에 내려갔거나 도는 중인 것의 수. */
    fun countOpenByProductionOrder(productionOrderId: Long): Long

    /** 계획됨이나 진행 중인 생산오더마다 취소되지 않은 마지막 작업지시. 작업일이 fromWorkDate 이후인 작업지시가 있는 생산오더는 빠진다. 끝나는 시각의 순서다. */
    fun findLastOfUnfinishedProductionOrders(fromWorkDate: LocalDate): List<LastWorkOrderDto>

    /** 그 설비에 작업일이 fromWorkDate 이후로 내려간 작업지시. 시작하는 시각의 순서다. */
    fun findReleasedOnEquipmentFrom(
        equipmentId: Long,
        fromWorkDate: LocalDate,
    ): List<QueuedWorkOrderDto>

    /** 그 설비에 작업일이 fromWorkDate 이후로 내려간 작업지시를 취소하고 취소한 수를 돌려준다. */
    fun updateCancelledOnEquipmentFrom(
        equipmentId: Long,
        fromWorkDate: LocalDate,
    ): Int

    /** 그 설비의 그 작업일에 매긴 가장 큰 순번. 없으면 null 이다. */
    fun findMaxSeqNo(
        equipmentId: Long,
        workDate: LocalDate,
    ): Long?

    /** 작업지시의 번호를 시퀀스에서 필요한 만큼 한 번에 받는다. */
    fun findNextWorkOrderIds(count: Int): List<Long>

    /** 작업지시 여러 개를 문장 하나로 넣는다. */
    fun insertWorkOrders(workOrders: List<WorkOrder>)
}
