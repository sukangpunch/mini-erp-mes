package com.minierp.core.mes.quality.fixture

import com.minierp.core.erp.planning.domain.ProductionOrder
import com.minierp.core.erp.planning.domain.ProductionOrderStatus
import com.minierp.core.erp.planning.mapper.ProductionOrderMapper
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.stock.fixture.StockFixture
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.production.domain.ProductionResult
import com.minierp.core.mes.production.domain.ResultStatus
import com.minierp.core.mes.production.fixture.ProductionFixture
import com.minierp.core.mes.production.fixture.WorkOrderRef
import com.minierp.core.mes.production.mapper.ProductionResultMapper
import com.minierp.core.mes.workorder.domain.WorkOrder
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.mapper.WorkOrderMapper
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * docs/domain/scenarios/defect-summary.md 의 "시나리오에 쓰는 공장"을 넣는다.
 * 사출 1라인에 eq03(M-01, S-LH, 수율 0.95)과 eq05(M-07, S-RH, 수율 0.90).
 * 11-24 의 작업지시 A(eq03, 1,000개, SHORT 50 STARTUP 20)와 B(eq05, 200개, BURR 30 SHORT 10), 11-25 의 C(eq03, 400개, SHORT 4).
 */
@Component
class DefectSummarySeed(
    private val masterFixture: MasterFixture,
    private val stockFixture: StockFixture,
    private val productionFixture: ProductionFixture,
    private val salesOrderService: SalesOrderService,
    private val productionOrderMapper: ProductionOrderMapper,
    private val workOrderMapper: WorkOrderMapper,
    private val productionResultMapper: ProductionResultMapper,
) {

    fun 시나리오_공장(): DefectSummaryRefs {
        val lineId = masterFixture.라인("사출 1라인", "INJECTION")
        val eq03 = masterFixture.라인의_설비(lineId, "eq03")
        val eq05 = masterFixture.라인의_설비(lineId, "eq05")
        val semiLh = masterFixture.반제품("S-LH")
        val semiRh = masterFixture.반제품("S-RH", "사이드 몰딩 RH 성형품")
        val m01 = masterFixture.금형("M-01", semiLh, cavityCount = 2, expectedYield = "0.95")
        val m07 = masterFixture.금형("M-07", semiRh, cavityCount = 1, expectedYield = "0.90")
        masterFixture.금형을_올릴_수_있다(m01, eq03)
        masterFixture.금형을_올릴_수_있다(m07, eq05)
        masterFixture.근무_달력(DAY_24, DAY_25)
        val (dayShift, _) = masterFixture.교대()
        masterFixture.불량_유형("SHORT", "미성형")
        masterFixture.불량_유형("BURR", "버")
        masterFixture.불량_유형("STARTUP", "초기허용불량", isStartupScrap = true)

        val (poLh, poRh) = 생산오더_둘(semiLh, semiRh)
        val ids = workOrderMapper.findNextWorkOrderIds(3).sorted()
        val a = 작업지시(ids[0], poLh, eq03, m01, DAY_24)
        val b = 작업지시(ids[1], poRh, eq05, m07, DAY_24)
        val c = 작업지시(ids[2], poLh, eq03, m01, DAY_25)

        실적(a, dayShift, cycleCount = 500, producedQty = 1000)
        실적(b, dayShift, cycleCount = 200, producedQty = 200)
        실적(c, dayShift, cycleCount = 200, producedQty = 400)
        productionFixture.불량(a, 50, DAY_24.atTime(9, 0), "SHORT")
        productionFixture.불량(a, 20, DAY_24.atTime(6, 30), "STARTUP")
        productionFixture.불량(b, 30, DAY_24.atTime(10, 0), "BURR")
        productionFixture.불량(b, 10, DAY_24.atTime(11, 0), "SHORT")
        productionFixture.불량(c, 4, DAY_25.atTime(9, 0), "SHORT")
        return DefectSummaryRefs(eq03, eq05, semiLh, semiRh)
    }

    private fun 생산오더_둘(
        semiLh: Long,
        semiRh: Long,
    ): Pair<Long, Long> {
        val finishedLh = masterFixture.완제품("F-LH")
        val finishedRh = masterFixture.완제품("F-RH", "사이드 몰딩 RH")
        val due = LocalDate.of(2026, 11, 27)
        val lines = listOf(NewSalesOrderLineDto(finishedLh, "F-LH", 100, due), NewSalesOrderLineDto(finishedRh, "F-RH", 100, due))
        val orderNo = salesOrderService.register(NewSalesOrderDto(masterFixture.고객("A사"), null, LocalDateTime.of(2026, 11, 20, 9, 0), lines)).orderNo
        return 생산오더(stockFixture.수주_줄의_번호(orderNo, 1), semiLh) to 생산오더(stockFixture.수주_줄의_번호(orderNo, 2), semiRh)
    }

    private fun 생산오더(
        salesOrderLineId: Long,
        itemId: Long,
    ): Long {
        val productionOrderId = productionOrderMapper.findNextProductionOrderId()
        productionOrderMapper.insertProductionOrder(
            ProductionOrder(
                productionOrderId, "PO-20261123-$productionOrderId", salesOrderLineId, null,
                itemId, 100, 104, LocalDate.of(2026, 11, 27), ProductionOrderStatus.PLANNED,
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
    ): WorkOrderRef {
        workOrderMapper.insertWorkOrders(
            listOf(
                WorkOrder(
                    workOrderId, "WO-$workOrderId", productionOrderId, equipmentId, moldId, workDate, seqNo = workOrderId, plannedQty = 1000,
                    plannedStartAt = workDate.atTime(6, 0), plannedEndAt = workDate.atTime(18, 0), WorkOrderStatus.RELEASED,
                ),
            ),
        )
        return WorkOrderRef(workOrderId, equipmentId)
    }

    private fun 실적(
        workOrder: WorkOrderRef,
        shiftId: Long,
        cycleCount: Long,
        producedQty: Long,
    ) {
        // 불량 칸은 요약이 읽지 않는다. 요약의 불량은 유형이 있는 불량 기록에서 센다
        productionResultMapper.mergeProductionResult(
            ProductionResult(workOrder.workOrderId, shiftId, cycleCount, producedQty, 0, producedQty, ResultStatus.OPEN, null),
        )
    }

    companion object {
        val DAY_24: LocalDate = LocalDate.of(2026, 11, 24)
        val DAY_25: LocalDate = LocalDate.of(2026, 11, 25)
    }
}
