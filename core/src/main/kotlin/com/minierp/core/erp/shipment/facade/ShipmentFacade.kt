package com.minierp.core.erp.shipment.facade

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.stereotype.Facade
import com.minierp.core.master.domain.WorkDay
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.shipment.dto.internal.FailedLineDto
import com.minierp.core.erp.shipment.dto.internal.ShipmentResultDto
import com.minierp.core.erp.shipment.dto.internal.ShippedLineDto
import com.minierp.core.erp.shipment.dto.internal.ShortLineDto
import java.time.Clock
import java.time.LocalDateTime

/**
 * 출하의 입구. 납기일이 된 계획된 수주 줄을 순서대로 하나씩 보낸다(SHIP-01). API 로 열지 않고 코드 안에서 부른다.
 * 2단계에서 매일 도는 출하 배치가 부른다. 결과는 돌려주기만 하고 저장하지 않는다.
 */
@Facade
class ShipmentFacade(
    private val lineShipmentFacade: LineShipmentFacade,
    private val salesOrderService: SalesOrderService,
    private val clock: Clock,
) {

    /** 트랜잭션 안에서 부르지 않는다. 수주 줄마다 따로 커밋해야 하는데, 부른 쪽의 트랜잭션에 합쳐지면 한 줄의 실패가 앞서 보낸 줄까지 되돌린다. */
    // 여기에 @Transactional 을 붙이지 않는다. 붙이면 모든 수주 줄이 한 트랜잭션이 되어 하나의 실패가 앞의 것까지 되돌린다
    fun shipDue(now: LocalDateTime = LocalDateTime.now(clock)): ShipmentResultDto {
        val shipped = mutableListOf<ShippedLineDto>()
        val short = mutableListOf<ShortLineDto>()
        val failed = mutableListOf<FailedLineDto>()

        // 납기일은 작업일로 센다. 새벽은 전날 작업일이라 그날이 납기인 줄은 아직 보내지 않는다
        for (line in salesOrderService.findPlannedLinesDueBy(WorkDay.dateOf(now))) {
            try {
                val result = lineShipmentFacade.ship(line.salesOrderLineId, now) ?: continue
                val shipment = result.shipment
                if (shipment != null) {
                    shipped += ShippedLineDto(line.orderNo, line.lineNo, shipment.shipmentNo, shipment.qty)
                } else {
                    short += ShortLineDto(line.orderNo, line.lineNo, result.shortQty)
                }
            } catch (e: BusinessException) {
                // 그 줄만 건너뛰고 다음 줄로 간다. 업무 오류가 아닌 것은 잡지 않는다
                failed += FailedLineDto(line.orderNo, line.lineNo, e.errorCode)
            }
        }
        return ShipmentResultDto(shipped, short, failed)
    }
}
