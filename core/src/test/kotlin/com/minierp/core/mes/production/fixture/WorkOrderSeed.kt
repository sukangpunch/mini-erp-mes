package com.minierp.core.mes.production.fixture

import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.erp.planning.domain.ProductionOrder
import com.minierp.core.erp.planning.domain.ProductionOrderStatus
import com.minierp.core.erp.planning.mapper.ProductionOrderMapper
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.stock.fixture.StockFixture
import com.minierp.core.mes.workorder.domain.WorkOrder
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.mapper.WorkOrderMapper
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 매퍼 테스트가 쓸 작업지시를 계획을 거치지 않고 넣는다. 계획은 수주 줄마다 따로 커밋해 롤백으로 지워지지 않기 때문이다.
 * 수주, 생산오더, 설비, 금형, 근무 달력까지 함께 넣는다. 테스트의 트랜잭션 안에서 넣으므로 롤백으로 지워진다.
 */
@Component
class WorkOrderSeed(
    private val masterFixture: MasterFixture,
    private val stockFixture: StockFixture,
    private val salesOrderService: SalesOrderService,
    private val productionOrderMapper: ProductionOrderMapper,
    private val workOrderMapper: WorkOrderMapper,
) {

    /** 11-24 화요일의 사출 작업지시(S-LH, eq03, 금형 M-01) 둘. 같은 설비에 순번 1과 2로 넣는다. */
    fun 사출_작업지시_둘(): Pair<WorkOrderRef, WorkOrderRef> {
        val (first, second) = 작업지시들(masterFixture.사출기("eq03"), cavityCount = 2, plannedQtys = listOf(104, 104))
        return first to second
    }

    /**
     * 이미 있는 설비에 11-24 의 사출 작업지시(S-LH, 금형 M-01)를 지시 수량마다 하나씩 6시간 간격으로 넣는다.
     * 작업지시 번호는 "WO-20261124-{번호}" 다.
     */
    fun 작업지시들(
        equipmentId: Long,
        cavityCount: Long,
        plannedQtys: List<Long>,
    ): List<WorkOrderRef> {
        val finishedId = masterFixture.완제품("F-LH")
        val semiId = masterFixture.반제품("S-LH")
        val line = NewSalesOrderLineDto(finishedId, "F-LH", 100, LocalDate.of(2026, 11, 27))
        val orderNo = salesOrderService.register(NewSalesOrderDto(masterFixture.고객("A사"), null, LocalDateTime.of(2026, 11, 20, 9, 0), listOf(line))).orderNo
        val productionOrderId = productionOrderMapper.findNextProductionOrderId()
        productionOrderMapper.insertProductionOrder(
            ProductionOrder(
                productionOrderId, "PO-20261123-$productionOrderId", stockFixture.수주_줄의_번호(orderNo), null,
                semiId, 100, 104, LocalDate.of(2026, 11, 27), ProductionOrderStatus.PLANNED,
            ),
        )
        val moldId = masterFixture.금형("M-01", semiId, cavityCount)
        masterFixture.금형을_올릴_수_있다(moldId, equipmentId)
        masterFixture.근무_달력(WORK_DATE, WORK_DATE)

        val ids = workOrderMapper.findNextWorkOrderIds(plannedQtys.size).sorted()
        workOrderMapper.insertWorkOrders(
            ids.mapIndexed { index, id ->
                WorkOrder(
                    id, "WO-20261124-$id", productionOrderId, equipmentId, moldId, WORK_DATE, seqNo = index + 1L, plannedQty = plannedQtys[index],
                    plannedStartAt = WORK_DATE.atTime(6 + index * 6, 0), plannedEndAt = WORK_DATE.atTime(12 + index * 6, 0), WorkOrderStatus.RELEASED,
                )
            },
        )
        return ids.map { WorkOrderRef(it, equipmentId) }
    }

    companion object {
        val WORK_DATE: LocalDate = LocalDate.of(2026, 11, 24)
    }
}
