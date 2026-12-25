package com.minierp.core.mes.dispatch.listener

import com.minierp.core.mes.dispatch.support.DispatchWorker
import com.minierp.core.gameclock.event.FactoryResetEvent
import com.minierp.core.gameclock.event.GameClockChangedEvent
import com.minierp.core.gameclock.event.PlanFinishedEvent
import com.minierp.core.mes.workorder.event.WorkOrderMovedEvent
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionalEventListener

/** 시계와 경비원의 신호를 받아 걸 것을 표시만 한다. 거는 것은 창구 직원(DispatchWorker)이 다른 스레드에서 한다. */
@Component
class DispatchEventListener(
    private val dispatchWorker: DispatchWorker,
) {

    // 커밋된 뒤에 받아야 직원이 DB 에서 새 줄을 읽는다. 트랜잭션 밖에서 바뀌었으면 바로 받는다
    @TransactionalEventListener(fallbackExecution = true)
    fun onGameClockChanged(event: GameClockChangedEvent) = dispatchWorker.requestClock()

    // 경비원은 계획을 끝낸 것으로 커밋한 뒤에 알린다
    @EventListener
    fun onPlanFinished(event: PlanFinishedEvent) = dispatchWorker.requestOrderLists()

    // 옮긴 작업지시가 커밋된 뒤에 받아야 직원이 새 자리로 목록을 만든다(WOC-04)
    @TransactionalEventListener(fallbackExecution = true)
    fun onWorkOrderMoved(event: WorkOrderMovedEvent) = dispatchWorker.requestOrderLists()

    // 초기화는 새 시계보다 먼저 알린다. 직원은 목록을 지운 뒤에 시계를 건다(RST-08)
    @EventListener
    fun onFactoryReset(event: FactoryResetEvent) = dispatchWorker.requestClearOrderLists()
}
