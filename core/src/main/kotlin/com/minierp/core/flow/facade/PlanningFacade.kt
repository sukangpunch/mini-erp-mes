package com.minierp.core.flow.facade

import com.minierp.core.erp.planning.policy.LatenessCalculator
import com.minierp.core.erp.planning.service.PlanningLockService
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.flow.dto.internal.PlannedLineDto
import com.minierp.core.flow.dto.internal.PlanningResultDto
import com.minierp.core.flow.dto.internal.SkippedLineDto
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.stereotype.Facade
import com.minierp.core.master.domain.WorkDay
import com.minierp.core.master.service.WorkCalendarService
import com.minierp.core.mes.scheduling.dto.internal.ShortfallDto
import com.minierp.core.mes.scheduling.facade.SchedulingFacade
import org.springframework.beans.factory.annotation.Value
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDateTime

/**
 * 계획의 입구. 쌓인 수주 줄을 순서대로 하나씩 계획한다. API 로 열지 않고 코드 안에서 부른다.
 * 결과는 돌려주기만 하고 저장하지 않는다.
 */
@Facade
class PlanningFacade(
    private val linePlanningFacade: LinePlanningFacade,
    private val shortfallPlanningFacade: ShortfallPlanningFacade,
    private val schedulingFacade: SchedulingFacade,

    private val salesOrderService: SalesOrderService,
    private val workCalendarService: WorkCalendarService,
    private val planningLockService: PlanningLockService,
    private val clock: Clock,

    @Value("\${minierp.planning.horizon-days}") private val horizonDays: Long,
) {

    /** 시계의 지금으로 계획한다. 트랜잭션 안에서 부르지 않는다. */
    // 기본값 인자로 두지 않는다. 기본값은 프록시의 빈 칸(clock)을 읽어 실패한다. 열쇠를 쥘 트랜잭션은 여기서 연다
    @Transactional
    fun plan(): PlanningResultDto = plan(LocalDateTime.now(clock))

    /**
     * 트랜잭션 안에서 부르지 않는다. 수주 줄은 다른 연결에서 계획하므로 부른 쪽이 아직 커밋하지 않은 수주를 보지 못한다.
     * 밀린 경계의 계획을 돌릴 때는 지금 대신 그 경계의 시각을 넘긴다(CLK-06).
     */
    // 이 트랜잭션은 열쇠를 쥐고 있기만 한다. 수주 줄은 LinePlanningFacade 가 줄마다 새 트랜잭션으로 따로 커밋한다
    @Transactional
    fun plan(now: LocalDateTime): PlanningResultDto {
        // 계획은 한 번에 하나만 돈다. 다른 계획이 돌고 있으면 여기서 물러난다
        planningLockService.acquire()

        val today = now.toLocalDate()
        // 납기가 먼 주문이 가까운 자리와 재고를 먼저 차지하지 않게, 계획 기간 안의 줄만 계획한다
        val dueLimit = today.plusDays(horizonDays)
        // 근무 달력은 계획하는 동안 바뀌지 않는다. 줄마다 다시 읽지 않는다. 납기와 달리 작업일을 기준으로 읽는다
        val workingDays = workCalendarService.findWorkingDaysAfter(WorkDay.dateOf(now))

        val planned = mutableListOf<PlannedLineDto>()
        val skipped = mutableListOf<SkippedLineDto>()
        val appended = mutableListOf<ShortfallDto>()
        // 모자란 것을 새 수주 줄보다 먼저 붙인다. 새 줄이 설비의 맨 앞을 먼저 차지하지 않게 한다
        for (shortfall in schedulingFacade.findShortfalls(now)) {
            planningLockService.acquire()
            try {
                shortfallPlanningFacade.append(shortfall, now, workingDays)
                appended += shortfall
            } catch (e: BusinessException) {
                // 붙이지 못한 것은 다음 날 05:00 계획이 다시 본다
                skipped += SkippedLineDto(shortfall.orderNo, shortfall.lineNo, e.errorCode)
            }
        }

        for (line in salesOrderService.findOpenLinesDueBy(dueLimit)) {
            // 잠금을 쥔 연결이 도중에 끊기면 열쇠가 풀린다. 아직 쥐고 있는지 줄마다 확인하고, 아니면 멈춘다
            planningLockService.acquire()
            try {
                val linePlan = linePlanningFacade.plan(line, now, workingDays)
                planned += PlannedLineDto(
                    line.orderNo,
                    line.lineNo,
                    line.itemCode,
                    line.orderQty,
                    linePlan.reservedQty,
                    makeQty = line.orderQty - linePlan.reservedQty,
                    linePlan.readyDate,
                    lateDays = LatenessCalculator.lateDays(linePlan.readyDate, line.dueDate),
                )
            } catch (e: BusinessException) {
                // 계획할 수 없는 줄만 건너뛰고 다음 줄로 간다. 업무 오류가 아닌 것은 잡지 않는다
                skipped += SkippedLineDto(line.orderNo, line.lineNo, e.errorCode)
            }
        }
        return PlanningResultDto(planned, skipped, leftOutCount = salesOrderService.countOpenLinesDueAfter(dueLimit), appended)
    }
}
