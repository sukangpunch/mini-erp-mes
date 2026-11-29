package com.minierp.core.planning.facade

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.planning.dto.internal.PlannedLineDto
import com.minierp.core.planning.dto.internal.PlanningResultDto
import com.minierp.core.planning.dto.internal.SkippedLineDto
import com.minierp.core.salesorder.service.SalesOrderService
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * 계획의 입구. 쌓인 수주 줄을 순서대로 하나씩 계획한다. API 로 열지 않고 코드 안에서 부른다.
 * 지금은 완제품 재고로 전부 채워지는 수주 줄만 계획한다 (docs/plan/planning-slice.md 의 1단계).
 */
@Component
class PlanningFacade(
    private val linePlanningFacade: LinePlanningFacade,
    private val salesOrderService: SalesOrderService,

    private val clock: Clock,
    @Value("\${minierp.planning.horizon-days}") private val horizonDays: Long,
) {

    // 여기에 @Transactional 을 붙이지 않는다. 붙이면 모든 줄이 한 트랜잭션이 되어 한 줄의 실패가 앞의 줄까지 되돌린다
    fun plan(): PlanningResultDto {
        val now = LocalDateTime.now(clock)
        val today = now.toLocalDate()
        // 납기가 먼 주문이 가까운 자리와 재고를 먼저 차지하지 않게, 계획 기간 안의 줄만 계획한다
        val dueLimit = today.plusDays(horizonDays)

        val planned = mutableListOf<PlannedLineDto>()
        val skipped = mutableListOf<SkippedLineDto>()
        for (line in salesOrderService.findOpenLinesDueBy(dueLimit)) {
            try {
                linePlanningFacade.plan(line, now)
                // 재고로 채운 줄은 계획한 날에 준비된 것으로 본다
                planned += PlannedLineDto(line.orderNo, line.lineNo, readyDate = today, lateDays = lateDays(today, line.dueDate))
            } catch (e: BusinessException) {
                // 계획할 수 없는 줄만 건너뛰고 다음 줄로 간다. 업무 오류가 아닌 것은 잡지 않는다
                skipped += SkippedLineDto(line.orderNo, line.lineNo, e.errorCode)
            }
        }

        return PlanningResultDto(planned, skipped, leftOutCount = salesOrderService.countOpenLinesDueAfter(dueLimit))
    }

    // 늦는 것은 저장하지 않고 계산한다. 납기일에 준비되면 늦은 것이 아니다
    private fun lateDays(
        readyDate: LocalDate,
        dueDate: LocalDate,
    ): Long = maxOf(0, ChronoUnit.DAYS.between(dueDate, readyDate))
}
