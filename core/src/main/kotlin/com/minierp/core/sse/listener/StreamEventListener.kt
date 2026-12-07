package com.minierp.core.sse.listener

import com.minierp.core.production.event.EquipmentStatusChangedEvent
import com.minierp.core.production.event.ProductionRecalculatedEvent
import com.minierp.core.sse.facade.StreamFacade
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionalEventListener

/** 설비의 지금 상태가 바뀐 것과 실적을 다시 센 것을 공장 화면에 넘긴다. */
@Component
class StreamEventListener(
    private val streamFacade: StreamFacade,
) {

    // 커밋된 뒤에만 받는다. 넣다가 되돌아간 상태는 화면에 가지 않는다(SCR-02-4)
    @TransactionalEventListener
    fun onEquipmentStatusChanged(event: EquipmentStatusChangedEvent) = streamFacade.publishStatus(event)

    // 실적은 작업지시마다 따로 커밋한 뒤에 알리므로 트랜잭션을 기다리지 않는다
    @EventListener
    fun onProductionRecalculated(event: ProductionRecalculatedEvent) = streamFacade.publishProgress(event)
}
