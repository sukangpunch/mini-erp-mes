package com.minierp.core.mes.workorder.mapper

import com.minierp.core.mes.workorder.dto.internal.ChangeTargetDto
import com.minierp.core.mes.workorder.dto.internal.DestinationDto
import com.minierp.core.mes.workorder.dto.internal.NeighborWorkDto
import com.minierp.core.mes.workorder.dto.internal.PrecedingWorkDto
import com.minierp.core.mes.workorder.dto.internal.WaitingAssemblyDto
import org.apache.ibatis.annotations.Mapper
import java.time.LocalDate
import java.time.LocalDateTime

/** 작업지시를 다른 설비나 다른 작업일로 옮길 때 읽는 것. 기준정보와 수주의 테이블을 함께 읽는다. */
@Mapper
interface WorkOrderChangeMapper {

    fun findChangeTarget(workOrderNo: String): ChangeTargetDto?

    /** 없는 설비면 null, 금형을 올릴 수 없는 설비면 사이클 타임이 빈 줄이다. */
    fun findDestination(
        equipmentCode: String,
        moldId: Long,
    ): DestinationDto?

    /** 그 날이 달력에 있고 쉬지 않는 날이면 1, 아니면 0. */
    fun countWorkingDay(workDate: LocalDate): Long

    fun findNextWorkingDay(workDate: LocalDate): LocalDate?

    /** 그 설비에서 그 작업일까지의 마지막 작업지시와 남은 수량. 옮길 작업지시 자신과 취소된 것은 뺀다. */
    fun findPrecedingWork(
        equipmentId: Long,
        workDate: LocalDate,
        excludeWorkOrderId: Long,
    ): PrecedingWorkDto?

    /** 그 설비에서 그 작업일에 돌고 있는 작업지시. 뒤에 기다리는 작업이 얼마나 밀리는지 어림하는 데 쓴다. */
    fun findRunningWork(
        equipmentId: Long,
        workDate: LocalDate,
    ): PrecedingWorkDto?

    /** 그 설비에서 startAt 보다 먼저 시작하는 마지막 작업지시. 자신과 취소된 것은 뺀다. */
    fun findWorkBefore(
        equipmentId: Long,
        startAt: LocalDateTime,
        excludeWorkOrderId: Long,
    ): NeighborWorkDto?

    /** 그 설비에서 startAt 보다 늦게 시작하는 첫 작업지시. 자신과 취소된 것은 뺀다. */
    fun findWorkAfter(
        equipmentId: Long,
        startAt: LocalDateTime,
        excludeWorkOrderId: Long,
    ): NeighborWorkDto?

    /** 그 금형이 [startAt, endAt) 에 다른 설비에 잡힌 작업지시의 수. 옮길 작업지시 자신과 취소된 것은 세지 않는다. */
    fun countMoldOverlaps(
        moldId: Long,
        equipmentId: Long,
        startAt: LocalDateTime,
        endAt: LocalDateTime,
        excludeWorkOrderId: Long,
    ): Long

    /** 그 조립 생산오더의 아직 끝나지 않은 작업지시 가운데 작업일이 beforeWorkDate 보다 앞인 것. */
    fun findWaitingAssemblies(
        assemblyOrderId: Long,
        beforeWorkDate: LocalDate,
    ): List<WaitingAssemblyDto>

    /** 그 조립 생산오더를 채우는 사출 작업지시의 마지막 작업일. 취소된 것은 뺀다. */
    fun findLastMoldingWorkDate(assemblyOrderId: Long): LocalDate?

    /** 시작하지 않은 작업지시만 옮긴다. 고친 줄 수를 돌려주고, 그사이 시작했으면 0 이다(WOC-01). */
    fun updatePlace(
        workOrderId: Long,
        equipmentId: Long,
        workDate: LocalDate,
        seqNo: Long,
        plannedStartAt: LocalDateTime,
        plannedEndAt: LocalDateTime,
    ): Int
}
