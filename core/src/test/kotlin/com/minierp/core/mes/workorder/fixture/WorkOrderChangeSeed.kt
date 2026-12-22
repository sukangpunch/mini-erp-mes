package com.minierp.core.mes.workorder.fixture

import com.minierp.core.erp.planning.domain.ProductionOrder
import com.minierp.core.erp.planning.domain.ProductionOrderStatus
import com.minierp.core.erp.planning.mapper.ProductionOrderMapper
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.stock.fixture.StockFixture
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.workorder.domain.WorkOrder
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.mapper.WorkOrderMapper
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 작업지시 변경의 시나리오(docs/domain/scenarios/work-order-change.md)를 계획 없이 넣는다.
 *
 * - 사출기 eq03, eq05 와 조립기 as01. 금형 M-01(성형품 S-LH, 칸 2)은 eq03 에서 40초, eq05 에서 50초다
 * - 수주 줄 하나(F-LH 600개, 납기 11-27)에 조립 생산오더와 그것을 채우는 사출 생산오더
 * - 사출 B: eq03, 11-24 08:00 ~ 11:20 (600개 = 300사이클 x 40초)
 * - 사출 C: eq05, 11-24 15:00 ~ 끝 시각(기본 19:00). 같은 금형이라 C 뒤에 B 를 붙여도 셋업이 없다
 * - 조립 D: as01, 11-25 06:00 ~ 11:00
 * - 근무 달력은 11-23 ~ 11-30 이고 토요일과 일요일은 쉰다
 */
@Component
class WorkOrderChangeSeed(
    private val masterFixture: MasterFixture,
    private val stockFixture: StockFixture,
    private val salesOrderService: SalesOrderService,
    private val productionOrderMapper: ProductionOrderMapper,
    private val workOrderMapper: WorkOrderMapper,
) {

    fun 고장_난_설비의_작업지시(cEndAt: LocalDateTime = DAY.atTime(19, 0)): WorkOrderChangeRefs {
        val finishedId = masterFixture.완제품("F-LH")
        val semiId = masterFixture.반제품("S-LH")
        masterFixture.자재명세(finishedId, semiId)
        val eq03 = masterFixture.사출기("eq03")
        val eq05 = masterFixture.사출기("eq05")
        val as01 = masterFixture.조립기("as01")
        val moldId = masterFixture.금형("M-01", semiId, cavityCount = 2)
        masterFixture.금형을_올릴_수_있다(moldId, eq03, "40")
        masterFixture.금형을_올릴_수_있다(moldId, eq05, "50")
        val jigId = masterFixture.받침대("J-01", finishedId)
        masterFixture.금형을_올릴_수_있다(jigId, as01, "30")
        masterFixture.근무_달력(LocalDate.of(2026, 11, 23), LocalDate.of(2026, 11, 30))

        val line = NewSalesOrderLineDto(finishedId, "F-LH", 600, DUE_DATE)
        val orderNo = salesOrderService.register(NewSalesOrderDto(masterFixture.고객("A사"), null, LocalDateTime.of(2026, 11, 20, 9, 0), listOf(line))).orderNo
        val lineId = stockFixture.수주_줄의_번호(orderNo)
        val assemblyOrderId = productionOrder(lineId, null, finishedId)
        val moldingOrderId = productionOrder(lineId, assemblyOrderId, semiId)

        val b = workOrder(moldingOrderId, eq03, moldId, DAY, DAY.atTime(8, 0), DAY.atTime(11, 20))
        val c = workOrder(moldingOrderId, eq05, moldId, DAY, DAY.atTime(15, 0), cEndAt)
        val d = workOrder(assemblyOrderId, as01, jigId, NEXT_DAY, NEXT_DAY.atTime(6, 0), NEXT_DAY.atTime(11, 0))
        return WorkOrderChangeRefs(orderNo, moldId, moldingOrderId, eq03, b, c, d)
    }

    /** 이미 넣은 사출 생산오더에 eq03 의 작업지시를 하나 더 넣는다. 금형이 다른 설비에 잡힌 경우를 만든다. */
    fun eq03에_사출_작업지시를_더한다(
        refs: WorkOrderChangeRefs,
        startAt: LocalDateTime,
        endAt: LocalDateTime,
    ): String = workOrder(refs.moldingOrderId, refs.eq03, refs.moldId, startAt.toLocalDate(), startAt, endAt)

    fun 진행_중으로_바꾼다(workOrderNo: String) {
        val workOrderId = checkNotNull(workOrderMapper.findKeyByWorkOrderNo(workOrderNo)).workOrderId
        workOrderMapper.updateStatus(workOrderId, WorkOrderStatus.RELEASED, WorkOrderStatus.RUNNING)
    }

    private fun productionOrder(
        salesOrderLineId: Long,
        parentId: Long?,
        itemId: Long,
    ): Long {
        val id = productionOrderMapper.findNextProductionOrderId()
        productionOrderMapper.insertProductionOrder(
            ProductionOrder(id, "PO-20261123-$id", salesOrderLineId, parentId, itemId, 600, 600, DUE_DATE, ProductionOrderStatus.PLANNED),
        )
        return id
    }

    // 작업지시 번호 = WO-작업일-번호. 같은 설비의 그날 순번은 넣는 순서다
    private fun workOrder(
        productionOrderId: Long,
        equipmentId: Long,
        moldId: Long,
        workDate: LocalDate,
        startAt: LocalDateTime,
        endAt: LocalDateTime,
    ): String {
        val id = workOrderMapper.findNextWorkOrderIds(1).single()
        val workOrderNo = "WO-${workDate.toString().replace("-", "")}-$id"
        val seqNo = (workOrderMapper.findMaxSeqNo(equipmentId, workDate) ?: 0) + 1
        workOrderMapper.insertWorkOrders(
            listOf(WorkOrder(id, workOrderNo, productionOrderId, equipmentId, moldId, workDate, seqNo, 600, startAt, endAt, WorkOrderStatus.RELEASED)),
        )
        return workOrderNo
    }

    companion object {
        val DAY: LocalDate = LocalDate.of(2026, 11, 24)
        val NEXT_DAY: LocalDate = LocalDate.of(2026, 11, 25)
        val DUE_DATE: LocalDate = LocalDate.of(2026, 11, 27)
    }
}

/** 넣은 작업지시의 번호. b 와 c 는 사출, d 는 조립이다. */
data class WorkOrderChangeRefs(
    val orderNo: String,
    val moldId: Long,
    val moldingOrderId: Long,
    val eq03: Long,
    val b: String,
    val c: String,
    val d: String,
)
