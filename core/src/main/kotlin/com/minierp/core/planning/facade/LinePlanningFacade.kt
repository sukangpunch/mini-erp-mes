package com.minierp.core.planning.facade

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.planning.exception.PlanningErrorCode.PRODUCTION_NOT_SUPPORTED
import com.minierp.core.salesorder.dto.internal.OpenSalesOrderLineDto
import com.minierp.core.salesorder.service.SalesOrderService
import com.minierp.core.stock.service.StockService
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * 수주 줄 하나를 계획한다. 줄 하나가 한 트랜잭션이다.
 * PlanningFacade 안의 메서드로 두면 @Transactional 이 걸리지 않아 클래스를 나눴다.
 */
@Component
class LinePlanningFacade(
    private val salesOrderService: SalesOrderService,
    private val stockService: StockService,
) {

    /** 예약과 상태 변경이 함께 커밋되거나 함께 되돌아간다. 계획할 수 없으면 업무 예외를 던진다. */
    @Transactional
    fun plan(
        line: OpenSalesOrderLineDto,
        now: LocalDateTime,
    ) {
        if (!stockService.reserveFromStock(line.salesOrderLineId, line.itemId, line.orderQty, now)) {
            throw BusinessException(PRODUCTION_NOT_SUPPORTED, listOf("${line.orderNo}의 ${line.lineNo}번 줄"))
        }

        salesOrderService.markPlanned(line.salesOrderLineId)
    }
}
