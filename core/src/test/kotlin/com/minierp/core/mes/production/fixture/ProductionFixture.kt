package com.minierp.core.mes.production.fixture

import com.minierp.core.mes.production.domain.CycleLog
import com.minierp.core.mes.production.domain.EquipmentStatusLog
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.LocalDateTime

/** 설비가 없는 단계의 준비 데이터. 사이클 기록과 불량 기록을 직접 넣고, 계산된 실적을 읽어 확인한다. */
@Component
class ProductionFixture(
    private val mapper: ProductionFixtureMapper,
) {

    /** 그 품목을 그 작업일에 만드는 작업지시. 계획이 만든 것을 찾는다. */
    fun 작업지시(
        itemCode: String,
        workDate: LocalDate,
    ): WorkOrderRef = mapper.findWorkOrderRef(itemCode, workDate)

    /** 그 품목의 생산오더. 같은 품목의 생산오더가 여럿이면 먼저 만든 것이다. */
    fun 생산오더(itemCode: String): Long = mapper.findProductionOrderId(itemCode)

    /** count 번의 사이클을 from 부터 everySec 초마다 찍힌 것으로 넣는다. 순번은 그 설비의 마지막 것에 이어 붙인다. */
    fun 사이클(
        workOrder: WorkOrderRef,
        count: Long,
        from: LocalDateTime,
        everySec: Long = 45,
    ) {
        mapper.insertCycles(workOrder.equipmentId, mapper.findMaxCycleSeq(workOrder.equipmentId), workOrder.workOrderId, from, everySec, count)
    }

    /** 검사가 발견한 불량 한 건. */
    fun 불량(
        workOrder: WorkOrderRef,
        qty: Long,
        detectedAt: LocalDateTime,
        defectTypeCode: String = "SILVER_STREAK",
    ) {
        mapper.insertDefect(
            workOrder.equipmentId,
            mapper.findMaxInspectionSeq(workOrder.equipmentId) + 1,
            workOrder.workOrderId,
            defectTypeCode,
            qty,
            detectedAt,
        )
    }

    /** 그 설비의 사이클 기록 전부. 순번의 순서다. */
    fun 사이클_기록(equipmentId: Long): List<CycleLog> = mapper.findCycleLogs(equipmentId)

    /** 그 설비의 상태 기록 전부. 순번의 순서다. */
    fun 상태_기록(equipmentId: Long): List<EquipmentStatusLog> = mapper.findEquipmentStatusLogs(equipmentId)

    /** 생산실적 전부. 작업지시가 시작하는 시각, 교대가 시작하는 시각의 순서다. */
    fun 실적들(): List<ResultRow> = mapper.findResults()
}
