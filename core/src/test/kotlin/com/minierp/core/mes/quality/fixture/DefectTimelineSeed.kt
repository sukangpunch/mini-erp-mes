package com.minierp.core.mes.quality.fixture

import com.minierp.core.erp.planning.domain.ProductionOrder
import com.minierp.core.erp.planning.domain.ProductionOrderStatus
import com.minierp.core.erp.planning.mapper.ProductionOrderMapper
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.stock.fixture.StockFixture
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.production.fixture.ProductionFixture
import com.minierp.core.mes.production.fixture.WorkOrderRef
import com.minierp.core.mes.workorder.domain.WorkOrder
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.mapper.WorkOrderMapper
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * docs/domain/scenarios/defect-timeline.md 의 "시나리오에 쓰는 공장"을 넣는다.
 * 11-24 의 eq05 작업지시 B(06~14시)와 D(14시~다음 날 06시), eq03 의 A, 11-25 의 eq05 작업지시 E.
 * D 의 불량 하나(SHORT 5)는 검사가 늦어 작업일이 끝난 11-25 06:03 에 찾았다.
 */
@Component
class DefectTimelineSeed(
    private val masterFixture: MasterFixture,
    private val stockFixture: StockFixture,
    private val productionFixture: ProductionFixture,
    private val salesOrderService: SalesOrderService,
    private val productionOrderMapper: ProductionOrderMapper,
    private val workOrderMapper: WorkOrderMapper,
) {

    fun 시나리오_공장(): DefectTimelineRefs {
        val lineId = masterFixture.라인("사출 1라인", "INJECTION")
        val eq03 = masterFixture.라인의_설비(lineId, "eq03")
        val eq05 = masterFixture.라인의_설비(lineId, "eq05")
        val semiRh = masterFixture.반제품("S-RH", "사이드 몰딩 RH 성형품")
        val m07 = masterFixture.금형("M-07", semiRh, cavityCount = 1, expectedYield = "0.90")
        val m08 = masterFixture.금형("M-08", semiRh, cavityCount = 1, expectedYield = "0.90")
        val m09 = masterFixture.금형("M-09", semiRh, cavityCount = 1, expectedYield = "0.90")
        masterFixture.금형을_올릴_수_있다(m07, eq05)
        masterFixture.금형을_올릴_수_있다(m08, eq05)
        masterFixture.금형을_올릴_수_있다(m09, eq03)
        masterFixture.근무_달력(DAY_24, DAY_25)
        masterFixture.불량_유형("SHORT", "미성형")
        masterFixture.불량_유형("BURR", "버")
        masterFixture.불량_유형("STARTUP", "초기허용불량", isStartupScrap = true)

        val productionOrderId = 생산오더(semiRh)
        val ids = workOrderMapper.findNextWorkOrderIds(4).sorted()
        val b = 작업지시(ids[0], productionOrderId, eq05, m07, DAY_24, DAY_24.atTime(6, 0), DAY_24.atTime(14, 0))
        val d = 작업지시(ids[1], productionOrderId, eq05, m08, DAY_24, DAY_24.atTime(14, 0), DAY_25.atTime(6, 0))
        val a = 작업지시(ids[2], productionOrderId, eq03, m09, DAY_24, DAY_24.atTime(6, 0), DAY_24.atTime(18, 0))
        val e = 작업지시(ids[3], productionOrderId, eq05, m07, DAY_25, DAY_25.atTime(6, 0), DAY_25.atTime(18, 0))

        productionFixture.불량(b, 2, DAY_24.atTime(8, 10), "STARTUP")
        productionFixture.불량(b, 20, DAY_24.atTime(10, 5), "BURR")
        productionFixture.불량(b, 3, DAY_24.atTime(10, 40), "SHORT")
        productionFixture.불량(b, 1, DAY_24.atTime(13, 20), "BURR")
        productionFixture.불량(d, 4, DAY_24.atTime(19, 30), "SHORT")
        productionFixture.불량(d, 2, DAY_25.atTime(5, 50), "BURR")
        productionFixture.불량(d, 5, DAY_25.atTime(6, 3), "SHORT")
        productionFixture.불량(a, 7, DAY_24.atTime(10, 0), "SHORT")
        productionFixture.불량(e, 1, DAY_25.atTime(7, 0), "BURR")
        return DefectTimelineRefs(eq03, eq05, d.workOrderId, "WO-${d.workOrderId}")
    }

    private fun 생산오더(itemId: Long): Long {
        val finishedRh = masterFixture.완제품("F-RH", "사이드 몰딩 RH")
        val due = LocalDate.of(2026, 11, 27)
        val lines = listOf(NewSalesOrderLineDto(finishedRh, "F-RH", 100, due))
        val orderNo = salesOrderService.register(NewSalesOrderDto(masterFixture.고객("A사"), null, LocalDateTime.of(2026, 11, 20, 9, 0), lines)).orderNo
        val productionOrderId = productionOrderMapper.findNextProductionOrderId()
        productionOrderMapper.insertProductionOrder(
            ProductionOrder(
                productionOrderId, "PO-20261123-$productionOrderId", stockFixture.수주_줄의_번호(orderNo, 1), null,
                itemId, 100, 104, due, ProductionOrderStatus.PLANNED,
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
        val DAY_24: LocalDate = LocalDate.of(2026, 11, 24)
        val DAY_25: LocalDate = LocalDate.of(2026, 11, 25)
    }
}
