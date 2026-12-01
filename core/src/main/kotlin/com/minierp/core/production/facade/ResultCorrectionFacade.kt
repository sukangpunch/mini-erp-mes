package com.minierp.core.production.facade

import com.minierp.core.planning.domain.ProductionOrder
import com.minierp.core.production.dto.internal.ShiftResultDto
import com.minierp.core.production.service.ProductionResultService
import com.minierp.core.stock.service.StockService
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * 마감된 실적 하나의 양품이 줄어든 정정을 한다. WorkOrderResultFacade 의 트랜잭션 안에서 저장점을 두고 돈다.
 * 줄일 재고가 없어 실패하면 이 정정만 저장점까지 되돌아가고 그 작업지시의 나머지 마감은 커밋된다(RES-08).
 * 같은 클래스 안의 메서드로 두면 저장점이 걸리지 않아 클래스를 나눴다.
 */
@Component
class ResultCorrectionFacade(
    private val productionResultService: ProductionResultService,
    private val stockService: StockService,
) {

    /** 실패하면 업무 예외를 그대로 올린다. 부르는 쪽이 받아 그 정정만 되돌린 것으로 알린다. */
    @Transactional(propagation = Propagation.NESTED)
    fun correctDecrease(
        workOrderId: Long,
        productionOrder: ProductionOrder,
        corrected: ShiftResultDto,
        diffQty: Long,
        correctedAt: LocalDateTime,
    ) {
        require(diffQty < 0) { "줄어든 정정만 받는다: $diffQty" }

        productionResultService.correct(workOrderId, corrected)
        // 예약을 먼저 줄여야 재고를 뺄 때 예약이 재고보다 많은 순간이 없다
        val closedGoodQty = productionResultService.sumClosedGoodQty(productionOrder.productionOrderId)
        stockService.matchProductionReservation(
            productionOrder.salesOrderLineId,
            productionOrder.itemId,
            minOf(productionOrder.requiredQty, closedGoodQty),
            correctedAt,
        )
        stockService.adjustProduction(productionOrder.itemId, diffQty, workOrderId, correctedAt)
    }
}
