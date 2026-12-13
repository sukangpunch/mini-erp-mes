package com.minierp.core.erp.salesorder.fixture

import com.minierp.core.erp.planning.domain.ProductionOrder
import com.minierp.core.erp.planning.domain.ProductionOrderStatus
import com.minierp.core.erp.planning.mapper.ProductionOrderMapper
import com.minierp.core.erp.salesorder.domain.OrderLineStatus
import com.minierp.core.erp.salesorder.domain.SalesOrder
import com.minierp.core.erp.salesorder.domain.SalesOrderLine
import com.minierp.core.erp.salesorder.mapper.SalesOrderMapper
import com.minierp.core.erp.stock.domain.ReservationSource
import com.minierp.core.erp.stock.domain.ReservationStatus
import com.minierp.core.erp.stock.domain.StockReservation
import com.minierp.core.erp.stock.mapper.StockMapper
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.workorder.domain.WorkOrder
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.mapper.WorkOrderMapper
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * docs/domain/scenarios/delivery-risk.md 의 "시나리오에 쓰는 공장"을 넣는다.
 * 시나리오의 오늘 12-01 을 고정 시계의 오늘 2026-11-23 에 맞췄다.
 * A 납기 11-25 필요 100 예약 60 남은 작업지시 1개 예정 40, B 11-24 필요 50 예약 50,
 * C 11-22 필요 30 예약 10, D 12-12 필요 100 예약 0, E 11-24 필요 20 예약 20 출하됨.
 */
@Component
class DeliveryRiskSeed(
    private val masterFixture: MasterFixture,
    private val salesOrderMapper: SalesOrderMapper,
    private val stockMapper: StockMapper,
    private val productionOrderMapper: ProductionOrderMapper,
    private val workOrderMapper: WorkOrderMapper,
) {

    fun 시나리오_공장(): DeliveryRiskRefs {
        val customerId = masterFixture.고객("납기위험사")
        val itemId = masterFixture.완제품("F-DR", "납기 위험 완제품")

        val a = 줄(customerId, itemId, "SO-DR-A", LocalDate.of(2026, 11, 25), 100, OrderLineStatus.PLANNED)
        val b = 줄(customerId, itemId, "SO-DR-B", LocalDate.of(2026, 11, 24), 50, OrderLineStatus.PLANNED)
        val c = 줄(customerId, itemId, "SO-DR-C", LocalDate.of(2026, 11, 22), 30, OrderLineStatus.PLANNED)
        줄(customerId, itemId, "SO-DR-D", LocalDate.of(2026, 12, 12), 100, OrderLineStatus.OPEN)
        val e = 줄(customerId, itemId, "SO-DR-E", LocalDate.of(2026, 11, 24), 20, OrderLineStatus.SHIPPED)

        예약(a, itemId, 60)
        예약(b, itemId, 50)
        예약(c, itemId, 10)
        예약(e, itemId, 20)

        남은_작업지시(a, itemId)
        return DeliveryRiskRefs(itemId, a, b, c)
    }

    private fun 줄(
        customerId: Long,
        itemId: Long,
        orderNo: String,
        dueDate: LocalDate,
        orderQty: Long,
        status: OrderLineStatus,
    ): Long {
        val salesOrderId = salesOrderMapper.findNextSalesOrderId()
        salesOrderMapper.insertSalesOrder(SalesOrder(salesOrderId, orderNo, customerId, null, LocalDateTime.of(2026, 11, 20, 9, 0)))
        val lineId = salesOrderMapper.findNextSalesOrderLineIds(1).single()
        salesOrderMapper.insertSalesOrderLines(listOf(SalesOrderLine(lineId, salesOrderId, 1, itemId, orderQty, dueDate, status)))
        return lineId
    }

    private fun 예약(
        salesOrderLineId: Long,
        itemId: Long,
        qty: Long,
    ) {
        stockMapper.insertStockReservation(
            StockReservation(
                stockMapper.findNextStockReservationId(), salesOrderLineId, itemId,
                ReservationSource.FROM_PRODUCTION, qty, ReservationStatus.ACTIVE,
                LocalDateTime.of(2026, 11, 22, 9, 0), null,
            ),
        )
    }

    private fun 남은_작업지시(
        salesOrderLineId: Long,
        itemId: Long,
    ) {
        val equipmentId = masterFixture.조립기("eq-dr")
        val moldId = masterFixture.받침대("J-DR", itemId)
        masterFixture.금형을_올릴_수_있다(moldId, equipmentId)
        masterFixture.근무_달력(LocalDate.of(2026, 11, 24), LocalDate.of(2026, 11, 24))
        val productionOrderId = productionOrderMapper.findNextProductionOrderId()
        productionOrderMapper.insertProductionOrder(
            ProductionOrder(
                productionOrderId, "PO-$productionOrderId", salesOrderLineId, null,
                itemId, 40, 40, LocalDate.of(2026, 11, 25), ProductionOrderStatus.IN_PROGRESS,
            ),
        )
        val workOrderId = workOrderMapper.findNextWorkOrderIds(1).single()
        workOrderMapper.insertWorkOrders(
            listOf(
                WorkOrder(
                    workOrderId, "WO-$workOrderId", productionOrderId, equipmentId, moldId,
                    LocalDate.of(2026, 11, 24), 1, 40,
                    LocalDateTime.of(2026, 11, 24, 6, 0), LocalDateTime.of(2026, 11, 24, 18, 0),
                    WorkOrderStatus.RELEASED,
                ),
            ),
        )
    }
}
