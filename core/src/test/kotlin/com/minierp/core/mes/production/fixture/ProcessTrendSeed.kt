package com.minierp.core.mes.production.fixture

import com.minierp.core.erp.planning.domain.ProductionOrder
import com.minierp.core.erp.planning.domain.ProductionOrderStatus
import com.minierp.core.erp.planning.mapper.ProductionOrderMapper
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.stock.fixture.StockFixture
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.production.domain.CycleLog
import com.minierp.core.mes.production.mapper.CycleLogMapper
import com.minierp.core.mes.workorder.domain.WorkOrder
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.mapper.WorkOrderMapper
import org.springframework.stereotype.Component
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * docs/domain/scenarios/process-trend.md 의 "시나리오에 쓰는 공장"을 넣는다.
 * 12-01 의 eq05 작업지시 B(06~14시)와 D(14시~다음 날 06시), 12-02 의 eq05 작업지시 E, 12-01 의 조립 설비 eq18 작업지시 F.
 * 표에 없는 사출의 공정값 다섯은 1 이고 조립의 공정값은 비어 있다.
 */
@Component
class ProcessTrendSeed(
    private val masterFixture: MasterFixture,
    private val stockFixture: StockFixture,
    private val salesOrderService: SalesOrderService,
    private val productionOrderMapper: ProductionOrderMapper,
    private val workOrderMapper: WorkOrderMapper,
    private val cycleLogMapper: CycleLogMapper,
) {

    private val equipmentIdToLastSeq = mutableMapOf<Long, Long>()

    fun 시나리오_공장(): ProcessTrendRefs {
        equipmentIdToLastSeq.clear()
        val injectionLine = masterFixture.라인("공정값 사출 라인", "INJECTION")
        val assemblyLine = masterFixture.라인("공정값 조립 라인", "ASSEMBLY")
        val eq05 = masterFixture.라인의_설비(injectionLine, "eq05")
        val eq18 = masterFixture.라인의_설비(assemblyLine, "eq18")
        val finishedRh = masterFixture.완제품("F-RH", "사이드 몰딩 RH")
        val semiRh = masterFixture.반제품("S-RH", "사이드 몰딩 RH 성형품")
        val m07 = masterFixture.금형("M-07", semiRh, cavityCount = 1, expectedYield = "0.90")
        val m08 = masterFixture.금형("M-08", semiRh, cavityCount = 1, expectedYield = "0.90")
        val jig = masterFixture.받침대("J-RH", finishedRh)
        masterFixture.금형을_올릴_수_있다(m07, eq05)
        masterFixture.금형을_올릴_수_있다(m08, eq05)
        masterFixture.금형을_올릴_수_있다(jig, eq18)
        masterFixture.근무_달력(DAY_01, DAY_02)

        val salesOrderLineId = 수주_줄(finishedRh)
        val semiOrder = 생산오더(salesOrderLineId, semiRh)
        val finishedOrder = 생산오더(salesOrderLineId, finishedRh)
        val ids = workOrderMapper.findNextWorkOrderIds(4).sorted()
        val b = 작업지시(ids[0], semiOrder, eq05, m07, DAY_01, DAY_01.atTime(6, 0), DAY_01.atTime(14, 0))
        val d = 작업지시(ids[1], semiOrder, eq05, m08, DAY_01, DAY_01.atTime(14, 0), DAY_02.atTime(6, 0))
        val e = 작업지시(ids[2], semiOrder, eq05, m07, DAY_02, DAY_02.atTime(6, 0), DAY_02.atTime(18, 0))
        val f = 작업지시(ids[3], finishedOrder, eq18, jig, DAY_01, DAY_01.atTime(6, 0), DAY_01.atTime(18, 0))

        사출(b, DAY_01.atTime(10, 0), "40", "60", "100")
        사출(b, DAY_01.atTime(10, 20), "40", "60", "100")
        사출(b, DAY_01.atTime(10, 40), "43", "45", "130")
        사출(d, DAY_01.atTime(19, 0), "50", "70", "90")
        사출(d, DAY_01.atTime(19, 30), "50", "72", "92")
        사출(e, DAY_02.atTime(7, 0), "41", "61", "101")
        조립(f, DAY_01.atTime(10, 0), "30")
        return ProcessTrendRefs(eq05, eq18, d.workOrderId, "WO-${d.workOrderId}")
    }

    /** 사출 사이클 하나. 금형 온도와 사출 압력 말고는 1 이다. */
    fun 사출(
        workOrder: WorkOrderRef,
        occurredAt: LocalDateTime,
        cycleTimeSec: String,
        moldTemp: String,
        injectionPressure: String,
    ) {
        cycleLogMapper.mergeCycleLog(
            CycleLog(
                workOrder.equipmentId, 다음_순번(workOrder.equipmentId), workOrder.workOrderId, occurredAt, BigDecimal(cycleTimeSec),
                BigDecimal.ONE, BigDecimal(moldTemp), BigDecimal.ONE, BigDecimal(injectionPressure), BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE,
            ),
        )
    }

    private fun 조립(
        workOrder: WorkOrderRef,
        occurredAt: LocalDateTime,
        cycleTimeSec: String,
    ) {
        cycleLogMapper.mergeCycleLog(
            CycleLog(
                workOrder.equipmentId, 다음_순번(workOrder.equipmentId), workOrder.workOrderId, occurredAt, BigDecimal(cycleTimeSec),
                null, null, null, null, null, null, null,
            ),
        )
    }

    private fun 다음_순번(equipmentId: Long): Long = equipmentIdToLastSeq.merge(equipmentId, 1L, Long::plus) ?: 1L

    private fun 수주_줄(finishedId: Long): Long {
        val due = LocalDate.of(2026, 12, 4)
        val lines = listOf(NewSalesOrderLineDto(finishedId, "F-RH", 100, due))
        val orderNo = salesOrderService.register(NewSalesOrderDto(masterFixture.고객("B사"), null, LocalDateTime.of(2026, 11, 28, 9, 0), lines)).orderNo
        return stockFixture.수주_줄의_번호(orderNo, 1)
    }

    private fun 생산오더(
        salesOrderLineId: Long,
        itemId: Long,
    ): Long {
        val productionOrderId = productionOrderMapper.findNextProductionOrderId()
        productionOrderMapper.insertProductionOrder(
            ProductionOrder(
                productionOrderId, "PO-20261130-$productionOrderId", salesOrderLineId, null,
                itemId, 100, 104, LocalDate.of(2026, 12, 4), ProductionOrderStatus.PLANNED,
            ),
        )
        return productionOrderId
    }

    private fun 작업지시(
        workOrderId: Long,
        productionOrderId: Long,
        equipmentId: Long,
        moldId: Long,
        workDate: LocalDate,
        startAt: LocalDateTime,
        endAt: LocalDateTime,
    ): WorkOrderRef {
        workOrderMapper.insertWorkOrders(
            listOf(
                WorkOrder(
                    workOrderId, "WO-$workOrderId", productionOrderId, equipmentId, moldId, workDate, seqNo = workOrderId, plannedQty = 100,
                    plannedStartAt = startAt, plannedEndAt = endAt, WorkOrderStatus.RELEASED,
                ),
            ),
        )
        return WorkOrderRef(workOrderId, equipmentId)
    }

    companion object {
        val DAY_01: LocalDate = LocalDate.of(2026, 12, 1)
        val DAY_02: LocalDate = LocalDate.of(2026, 12, 2)
    }
}
