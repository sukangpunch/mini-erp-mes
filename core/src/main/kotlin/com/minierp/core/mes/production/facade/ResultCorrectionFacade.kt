package com.minierp.core.mes.production.facade

import com.minierp.core.global.stereotype.Facade
import com.minierp.core.erp.planning.domain.ProductionOrder
import com.minierp.core.mes.production.dto.internal.ShiftResultDto
import com.minierp.core.mes.production.service.ProductionResultService
import com.minierp.core.erp.stock.service.StockService
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * 마감된 실적 하나를 실패할 수 있는 정정으로 고친다. WorkOrderResultFacade 의 트랜잭션 안에서 저장점을 두고 돈다.
 * 줄일 재고나 더 쓸 성형품이 없어 실패하면 이 정정만 저장점까지 되돌아가고 그 작업지시의 나머지 마감은 커밋된다(RES-08, ASM-04).
 * 같은 클래스 안의 메서드로 두면 저장점이 걸리지 않아 클래스를 나눴다.
 */
@Facade
class ResultCorrectionFacade(
    private val productionResultService: ProductionResultService,
    private val stockService: StockService,
) {

    /** 양품이 줄어든 정정. 실패하면 업무 예외를 그대로 올린다. 부르는 쪽이 받아 그 정정만 되돌린 것으로 알린다. */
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
        applyGoodDiff(workOrderId, productionOrder, diffQty, correctedAt)
    }

    /**
     * 늦게 온 조립 사이클로 성형품을 더 쓴 정정. 완제품의 양품 차이도 함께 맞춘다(ASM-04-1).
     * 더 쓸 성형품이 장부에 없으면 업무 예외를 그대로 올린다. 부르는 쪽이 받아 그 정정만 되돌리고 기다린다.
     */
    @Transactional(propagation = Propagation.NESTED)
    fun correctAssembly(
        workOrderId: Long,
        productionOrder: ProductionOrder,
        corrected: ShiftResultDto,
        goodDiffQty: Long,
        semiItemId: Long,
        semiQty: Long,
        correctedAt: LocalDateTime,
    ) {
        // 사이클 기록은 지워지지 않으므로 쓴 성형품이 줄 일이 없다
        require(semiQty > 0) { "더 쓴 성형품이 있는 정정만 받는다: $semiQty" }

        productionResultService.correct(workOrderId, corrected)
        stockService.adjustAssemblyConsumption(productionOrder.salesOrderLineId, semiItemId, semiQty, workOrderId, correctedAt)
        applyGoodDiff(workOrderId, productionOrder, goodDiffQty, correctedAt)
    }

    // 예약이 재고보다 많은 순간이 없게, 늘면 넣은 뒤에 예약을 맞추고 줄면 예약을 먼저 줄인 뒤에 뺀다
    private fun applyGoodDiff(
        workOrderId: Long,
        productionOrder: ProductionOrder,
        goodDiffQty: Long,
        correctedAt: LocalDateTime,
    ) {
        if (goodDiffQty == 0L) return

        if (goodDiffQty > 0) stockService.adjustProduction(productionOrder.itemId, goodDiffQty, workOrderId, correctedAt)
        // 그 수주 줄 몫으로 필요 수량과 마감된 양품 가운데 작은 쪽이 예약되어 있어야 한다(RES-07, RES-08-4)
        val closedGoodQty = productionResultService.sumClosedGoodQty(productionOrder.productionOrderId)
        stockService.matchProductionReservation(
            productionOrder.salesOrderLineId,
            productionOrder.itemId,
            minOf(productionOrder.requiredQty, closedGoodQty),
            correctedAt,
        )
        if (goodDiffQty < 0) stockService.adjustProduction(productionOrder.itemId, goodDiffQty, workOrderId, correctedAt)
    }
}
