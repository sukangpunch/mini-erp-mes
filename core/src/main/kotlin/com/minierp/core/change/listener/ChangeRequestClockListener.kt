package com.minierp.core.change.listener

import com.minierp.core.change.event.ChangeRequestEndedEvent
import com.minierp.core.change.event.ChangeRequestProposedEvent
import com.minierp.core.gameclock.support.GameClock
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionalEventListener

/**
 * 변경안이 커밋된 뒤에 시계를 붙잡거나 푼다. 커밋 전에는 다른 스레드가 변경안을 보지 못해,
 * 그 사이에 경계의 일이 시계를 켜거나 되돌아간 거절이 시계를 켤 수 있기 때문이다.
 */
@Component
class ChangeRequestClockListener(
    private val gameClock: GameClock,
) {

    @TransactionalEventListener(fallbackExecution = true)
    fun onProposed(event: ChangeRequestProposedEvent) = gameClock.hold()

    @TransactionalEventListener(fallbackExecution = true)
    fun onEnded(event: ChangeRequestEndedEvent) = gameClock.resumeIfFree()
}
