package com.minierp.core.workorder.mapper

import com.minierp.core.workorder.domain.WorkOrder
import com.minierp.core.workorder.dto.internal.LastWorkOnEquipmentDto
import org.apache.ibatis.annotations.Mapper
import java.time.LocalDate
import java.time.LocalDateTime

@Mapper
interface WorkOrderMapper {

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
