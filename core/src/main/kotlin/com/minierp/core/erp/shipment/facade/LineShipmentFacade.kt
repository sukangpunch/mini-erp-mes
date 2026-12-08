package com.minierp.core.erp.shipment.facade

import com.minierp.core.global.stereotype.Facade
import com.minierp.core.erp.salesorder.domain.OrderLineStatus
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.shipment.dto.internal.LineShipmentDto
import com.minierp.core.erp.shipment.service.ShipmentService
import com.minierp.core.erp.stock.service.StockService
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * 수주 줄 하나를 보낸다. 출하, 재고 이동, 현재고, 예약, 수주 줄의 상태가 함께 커밋되거나 함께 되돌아간다.
 * ShipmentFacade 안의 메서드로 두면 줄마다 따로 커밋할 수 없어 클래스를 나눴다.
 */
@Facade
class LineShipmentFacade(
    private val shipmentService: ShipmentService,
    private val salesOrderService: SalesOrderService,
    private val stockService: StockService,
) {

    /** 계획된 줄이 아니면(그사이에 다른 곳이 보냈거나 취소됨) 아무것도 하지 않고 null 을 돌려준다. */
    @Transactional
    fun ship(
        salesOrderLineId: Long,
        shippedAt: LocalDateTime,
    ): LineShipmentDto? {
        // 두 곳이 같은 줄을 동시에 보내지 못하게 먼저 잠근다. 뒤에 온 쪽은 기다렸다가 보낸 뒤의 상태를 본다
        val line = salesOrderService.lockLine(salesOrderLineId)
        when (line.status) {
            OrderLineStatus.PLANNED -> Unit
            OrderLineStatus.OPEN, OrderLineStatus.SHIPPED, OrderLineStatus.CANCELLED -> return null
        }

        // 그 수주 줄 몫으로 잡아 둔 완제품만 본다. 누구의 몫도 아닌 재고는 끌어오지 않는다(SHIP-02)
        val reservedQty = stockService.lockReservedQtyOf(salesOrderLineId, line.itemId)
        // 모자라면 보내지 않는다. 나눠 보내지 않는다
        if (reservedQty < line.orderQty) return LineShipmentDto(shipment = null, shortQty = line.orderQty - reservedQty)

        val shipment = shipmentService.create(salesOrderLineId, line.orderQty, shippedAt)
        stockService.ship(salesOrderLineId, line.itemId, line.orderQty, shipment.shipmentId, shippedAt)
        salesOrderService.markShipped(salesOrderLineId)
        return LineShipmentDto(shipment, shortQty = 0)
    }
}
