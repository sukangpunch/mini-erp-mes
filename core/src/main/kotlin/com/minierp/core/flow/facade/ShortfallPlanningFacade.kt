package com.minierp.core.flow.facade

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.stereotype.Facade
import com.minierp.core.master.domain.WorkDay
import com.minierp.core.master.domain.WorkingDays
import com.minierp.core.mes.scheduling.dto.internal.ShortfallDto
import com.minierp.core.mes.scheduling.exception.SchedulingErrorCode.NO_SLOT_IN_WORK_CALENDAR
import com.minierp.core.mes.scheduling.facade.SchedulingFacade
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * 모자란 생산오더 하나를 이어 붙인다. 생산오더 하나가 한 트랜잭션이다.
 * PlanningFacade 안의 메서드로 두면 @Transactional 이 걸리지 않아 클래스를 나눴다.
 */
@Facade
class ShortfallPlanningFacade(
    private val schedulingFacade: SchedulingFacade,
) {

    /** 취소와 새 작업지시가 함께 커밋되거나 함께 되돌아간다. 붙일 수 없으면 업무 예외를 던진다. */
    // 입구가 열쇠를 쥔 트랜잭션 안에서 부른다. 생산오더마다 따로 커밋하려고 새 트랜잭션을 연다
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    fun append(
        shortfall: ShortfallDto,
        now: LocalDateTime,
        workingDays: WorkingDays,
    ) {
        // 계획한 작업일의 다음 근무일 06시의 맨 앞이다
        val planStart = WorkDay.startOf(workingDays.nextAfter(WorkDay.dateOf(now)) ?: throw BusinessException(NO_SLOT_IN_WORK_CALENDAR))
        schedulingFacade.appendShortfall(shortfall, planStart, workingDays)
    }
}
