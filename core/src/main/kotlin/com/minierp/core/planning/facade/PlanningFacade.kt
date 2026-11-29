package com.minierp.core.planning.facade

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.planning.dto.internal.PlannedLineDto
import com.minierp.core.planning.dto.internal.PlanningResultDto
import com.minierp.core.planning.dto.internal.SkippedLineDto
import com.minierp.core.planning.exception.PlanningErrorCode
import com.minierp.core.salesorder.dto.internal.OpenSalesOrderLineDto
import com.minierp.core.salesorder.service.SalesOrderService
import com.minierp.core.stock.service.StockService
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import org.springframework.transaction.support.TransactionOperations
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * 계획의 입구. 쌓인 수주 줄을 순서대로 하나씩 계획한다. API 로 열지 않고 코드 안에서 부른다.
 *
 * 지금은 구현 계획(docs/plan/planning-slice.md)의 1단계다. 완제품 재고로 전부 채워지는 수주 줄만 계획하고,
 * 생산이 필요한 수주 줄은 건너뛴다.
 */
@Component
class PlanningFacade(
    private val salesOrderService: SalesOrderService,
    private val stockService: StockService,

    private val transactionOperations: TransactionOperations,
    private val clock: Clock,
    @Value("\${minierp.planning.horizon-days}") private val horizonDays: Long,
) {

    fun plan(): PlanningResultDto {
        val now = LocalDateTime.now(clock)
        val today = now.toLocalDate()
        // 납기가 계획하는 날부터 horizonDays 일째까지인 수주 줄만 계획한다. 먼 주문이 가까운 자리와 재고를 먼저 차지하지 않게 한다
        val dueLimit = today.plusDays(horizonDays)

        val planned = mutableListOf<PlannedLineDto>()
        val skipped = mutableListOf<SkippedLineDto>()
        // 순서는 납기, 주문한 시각, 수주번호, 줄 번호다. 앞선 줄이 재고를 먼저 가져간다
        for (line in salesOrderService.findOpenLinesDueBy(dueLimit)) {
            try {
                // 수주 줄 하나가 한 묶음이다. 예약과 상태 변경이 함께 커밋되거나 함께 되돌아간다
                transactionOperations.executeWithoutResult { planLine(line, now) }
                // 재고로 채운 줄은 계획한 날에 준비된 것으로 본다
                planned += PlannedLineDto(line.orderNo, line.lineNo, readyDate = today, lateDays = lateDays(today, line.dueDate))
            } catch (e: BusinessException) {
                // 계획할 수 없는 줄만 건너뛰고 다음 줄로 간다. 이유는 결과로 알린다. 업무 오류가 아닌 것은 잡지 않는다
                skipped += SkippedLineDto(line.orderNo, line.lineNo, e.errorCode)
            }
        }

        return PlanningResultDto(planned, skipped, leftOutCount = salesOrderService.countOpenLinesDueAfter(dueLimit))
    }

    private fun planLine(
        line: OpenSalesOrderLineDto,
        now: LocalDateTime,
    ) {
        if (!stockService.reserveFromStock(line.salesOrderLineId, line.itemId, line.orderQty, now)) {
            throw BusinessException(PlanningErrorCode.PRODUCTION_NOT_SUPPORTED, listOf("${line.orderNo}의 ${line.lineNo}번 줄"))
        }

        salesOrderService.markPlanned(line.salesOrderLineId)
    }

    // 늦는 것은 저장하지 않고 계산한다. 준비되는 날이 납기보다 뒤면 그 차이만큼 늦는다. 납기일에 준비되면 늦은 것이 아니다
    private fun lateDays(
        readyDate: LocalDate,
        dueDate: LocalDate,
    ): Long = maxOf(0, ChronoUnit.DAYS.between(dueDate, readyDate))
}
