package com.minierp.core.flow.facade

import com.minierp.core.flow.exception.ResetErrorCode.RESET_DISABLED
import com.minierp.core.flow.exception.ResetErrorCode.RESET_NOT_DRAINED
import com.minierp.core.flow.service.ResetService
import com.minierp.core.flow.support.PendingConfirmation
import com.minierp.core.gameclock.dto.internal.GameClockStatusDto
import com.minierp.core.gameclock.event.FactoryResetEvent
import com.minierp.core.gameclock.exception.GameClockErrorCode.BOUNDARY_RUNNING
import com.minierp.core.gameclock.support.GameClock
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.stereotype.Facade
import com.minierp.core.mes.collector.infrastructure.CollectorBacklog
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.ApplicationEventPublisher
import java.time.Duration

/**
 * 시험 서버를 처음 상태로 되돌린다(RST-01 ~ RST-08). 거래와 시계를 비우고 게임 시계를 정한 시각에서 멈춘 채 다시 건다.
 * 경비원이 쉬는 사이에만 돌아, 경계의 일이 비우는 도중의 테이블을 읽지 않는다.
 */
@Facade
class ResetFacade(
    private val scheduledJobFacade: ScheduledJobFacade,

    private val resetService: ResetService,

    private val gameClock: GameClock,
    private val collectorBacklog: CollectorBacklog,
    private val pendingConfirmation: PendingConfirmation,

    private val applicationEventPublisher: ApplicationEventPublisher,
    @Value("\${minierp.reset.enabled}") private val enabled: Boolean,
    @Value("\${minierp.clock.boundary-wait}") private val boundaryWait: Duration,
    @Value("\${minierp.reset.settle}") private val settle: Duration,
) {

    init {
        // 다 지운 뒤에야 되돌릴 시각이 없음을 알면 시계의 줄이 사라진 채 남으므로 띄울 때 막는다
        check(!enabled || gameClock.canRestart()) { "초기화를 켜려면 minierp.clock.start-at 을 정하고 따라잡지 않아야 한다" }
    }

    fun isEnabled(): Boolean = enabled

    fun reset(): GameClockStatusDto {
        if (!enabled) throw BusinessException(RESET_DISABLED)
        // 경계의 일이 도는 동안에는 받지 않는다. 확인 카드가 떠 있거나 시계가 흐르는 중이면 받는다(RST-06)
        if (gameClock.isAtBoundary()) throw BusinessException(BOUNDARY_RUNNING)

        return scheduledJobFacade.whileAsleep {
            // 되돌리는 동안 수주와 공장 켜기, 멈추기를 경계의 일처럼 받지 않는다(CNF-03-3)
            gameClock.beginBoundary()
            try {
                resetWhileHeld()
            } finally {
                gameClock.endBoundary()
            }
        }
    }

    private fun resetWhileHeld(): GameClockStatusDto {
        // 시뮬레이터가 멈춘 시계를 받아 더 찍지 않을 때까지 두고, 대기열에 남은 옛 기록이 다 들어온 뒤에 비운다(RST-06-3)
        gameClock.pauseIfRunning()
        if (!settle.isZero) Thread.sleep(settle.toMillis())
        if (!collectorBacklog.awaitDrained(boundaryWait)) throw BusinessException(RESET_NOT_DRAINED)
        resetService.deleteTransactionTables()
        pendingConfirmation.clear()

        // 작업지시 목록을 먼저 지우고 새 시계를 건다. 시뮬레이터는 시계가 뒤로 간 것으로 초기화를 안다(RST-08)
        applicationEventPublisher.publishEvent(FactoryResetEvent)
        return gameClock.restart()
    }
}
