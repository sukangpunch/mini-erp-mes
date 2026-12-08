package com.minierp.core.mes.production.facade

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.stereotype.Facade
import com.minierp.core.master.domain.WorkDay
import com.minierp.core.erp.planning.service.ProductionOrderService
import com.minierp.core.mes.production.dto.internal.FailedWorkOrderDto
import com.minierp.core.mes.production.dto.internal.RecalculationResultDto
import com.minierp.core.mes.production.event.ProductionRecalculatedEvent
import com.minierp.core.mes.production.service.ProductionResultService
import com.minierp.core.mes.workorder.service.WorkOrderService
import org.springframework.context.ApplicationEventPublisher
import java.time.Clock
import java.time.LocalDateTime

/**
 * 실적을 다시 계산하는 입구. API 로 열지 않고 코드 안에서 부른다.
 * 끝난 교대와 작업지시의 실적은 마감해 재고에 넣고, 마감한 뒤에 늦게 온 기록은 정정 이동으로 맞춘다(RES-08).
 */
@Facade
class ProductionResultFacade(
    private val workOrderResultFacade: WorkOrderResultFacade,
    private val workOrderService: WorkOrderService,
    private val productionOrderService: ProductionOrderService,
    private val productionResultService: ProductionResultService,
    private val clock: Clock,
    private val applicationEventPublisher: ApplicationEventPublisher,
) {

    /** 설비에 내려갔거나 도는 중이고 작업일이 지금의 작업일까지인 작업지시를 하나씩 다시 계산한다. */
    // 여기에 @Transactional 을 붙이지 않는다. 붙이면 모든 작업지시가 한 트랜잭션이 되어 하나의 실패가 앞의 것까지 되돌린다
    fun recalculateActive(now: LocalDateTime = LocalDateTime.now(clock)): RecalculationResultDto {
        var recalculatedCount = 0
        val failed = mutableListOf<FailedWorkOrderDto>()

        // 새벽은 전날 작업일이다. 달력의 날짜로 읽으면 아직 시작하지 않은 작업일의 작업지시까지 본다
        for (workOrderId in workOrderService.findActiveIds(until = WorkDay.dateOf(now))) {
            try {
                // 막힌 정정이 있으면 나머지는 커밋됐지만 다시 계산하지 못한 것으로 알린다
                val blocked = workOrderResultFacade.recalculate(workOrderId, now)
                if (blocked == null) recalculatedCount++ else failed += FailedWorkOrderDto(workOrderId, blocked)
            } catch (e: BusinessException) {
                // 그 작업지시만 건너뛰고 다음으로 간다. 업무 오류가 아닌 것은 잡지 않는다
                failed += FailedWorkOrderDto(workOrderId, e.errorCode)
            }
        }

        // 작업지시마다 따로 커밋했으므로 트랜잭션을 기다리지 않고 바로 알린다
        applicationEventPublisher.publishEvent(ProductionRecalculatedEvent(now))
        return RecalculationResultDto(recalculatedCount, failed)
    }

    /** 작업지시 하나를 다시 계산한다. 이미 끝난 작업지시도 받는다. 그 기록이 늦게 들어왔을 때 부른다. */
    fun recalculate(
        workOrderId: Long,
        now: LocalDateTime = LocalDateTime.now(clock),
    ) {
        // 막힌 정정은 그것만 되돌아갔고 나머지는 커밋됐다. 부른 쪽이 알 수 있게 업무 오류로 알린다
        workOrderResultFacade.recalculate(workOrderId, now)?.let { throw BusinessException(it, listOf("작업지시 $workOrderId")) }
    }

    /** 생산오더가 양품을 몇 개 모자라게 끝났는지. 남은 작업지시가 있거나 모자라지 않으면 0 이다. */
    fun findShortageQty(productionOrderId: Long): Long {
        val requiredQty = productionOrderService.find(productionOrderId).requiredQty
        // 남은 작업지시가 채울 수 있으므로 아직 모자란 것이 아니다(RES-09-3)
        if (workOrderService.countOpen(productionOrderId) > 0) return 0
        // 모자란 수량은 저장하지 않고 필요 수량과 마감된 양품에서 그때그때 계산한다
        return (requiredQty - productionResultService.sumClosedGoodQty(productionOrderId)).coerceAtLeast(0)
    }
}
