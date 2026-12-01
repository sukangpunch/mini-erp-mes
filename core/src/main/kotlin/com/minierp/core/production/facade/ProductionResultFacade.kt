package com.minierp.core.production.facade

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.domain.WorkDay
import com.minierp.core.production.dto.internal.FailedWorkOrderDto
import com.minierp.core.production.dto.internal.RecalculationResultDto
import com.minierp.core.workorder.service.WorkOrderService
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.LocalDateTime

/**
 * 실적을 다시 계산하는 입구. API 로 열지 않고 코드 안에서 부른다.
 * 지금은 사이클과 불량을 세어 실적을 적는 데까지다. 마감과 재고 입고는 아직 없다 (docs/plan/production-result-slice.md 의 PR 1).
 */
@Component
class ProductionResultFacade(
    private val workOrderResultFacade: WorkOrderResultFacade,
    private val workOrderService: WorkOrderService,
    private val clock: Clock,
) {

    /** 설비에 내려갔거나 도는 중이고 작업일이 지금의 작업일까지인 작업지시를 하나씩 다시 계산한다. */
    // 여기에 @Transactional 을 붙이지 않는다. 붙이면 모든 작업지시가 한 트랜잭션이 되어 하나의 실패가 앞의 것까지 되돌린다
    fun recalculateActive(now: LocalDateTime = LocalDateTime.now(clock)): RecalculationResultDto {
        var recalculatedCount = 0
        val failed = mutableListOf<FailedWorkOrderDto>()

        // 새벽은 전날 작업일이다. 달력의 날짜로 읽으면 아직 시작하지 않은 작업일의 작업지시까지 본다
        for (workOrderId in workOrderService.findActiveIds(until = WorkDay.dateOf(now))) {
            try {
                workOrderResultFacade.recalculate(workOrderId, now)
                recalculatedCount++
            } catch (e: BusinessException) {
                // 그 작업지시만 건너뛰고 다음으로 간다. 업무 오류가 아닌 것은 잡지 않는다
                failed += FailedWorkOrderDto(workOrderId, e.errorCode)
            }
        }
        return RecalculationResultDto(recalculatedCount, failed)
    }

    /** 작업지시 하나를 다시 계산한다. 이미 끝난 작업지시도 받는다. 그 기록이 늦게 들어왔을 때 부른다. */
    fun recalculate(
        workOrderId: Long,
        now: LocalDateTime = LocalDateTime.now(clock),
    ) {
        workOrderResultFacade.recalculate(workOrderId, now)
    }

    /** 생산오더가 양품을 몇 개 모자라게 끝났는지. 남은 작업지시가 있거나 모자라지 않으면 0 이다. */
    fun findShortageQty(productionOrderId: Long): Long = TODO("PR 2에서 만든다")
}
