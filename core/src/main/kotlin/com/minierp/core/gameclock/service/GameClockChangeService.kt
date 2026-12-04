package com.minierp.core.gameclock.service

import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.domain.GameClockChange
import com.minierp.core.gameclock.event.GameClockChangedEvent
import com.minierp.core.gameclock.mapper.GameClockChangeMapper
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Service
class GameClockChangeService(
    private val gameClockChangeMapper: GameClockChangeMapper,

    private val applicationEventPublisher: ApplicationEventPublisher,
) {

    /** 시계를 바꾼 기록을 한 줄 넣는다. 기준 게임 시각은 부른 쪽이 그 순간의 게임 시각으로 계산해 넘긴다. */
    // 부른 쪽과 따로 커밋한다. 업무가 되돌아갈 때 이 줄만 사라지면 게임 시계가 쥔 줄과 DB가 어긋난다
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    fun record(
        changeType: ClockChangeType,
        baseReal: LocalDateTime,
        baseGame: LocalDateTime,
        speed: Long,
    ): GameClockChange {
        val change = GameClockChange(gameClockChangeMapper.findNextGameClockChangeId(), changeType, baseReal, baseGame, speed)
        gameClockChangeMapper.insertGameClockChange(change)
        // 설비에 시계를 다시 건다. 듣는 쪽은 이 트랜잭션이 커밋된 뒤에 받는다(PUB-01)
        applicationEventPublisher.publishEvent(GameClockChangedEvent(change.gameClockChangeId))
        return change
    }

    /** 지금의 시계. 아직 시작하지 않았으면 null 이다. */
    @Transactional(readOnly = true)
    fun findLatest(): GameClockChange? = gameClockChangeMapper.findLatest()

    /** 시계가 시작한 게임 시각. 한 번도 돌지 않은 경계의 일은 이 시각부터 돈다. 아직 시작하지 않았으면 null 이다. */
    @Transactional(readOnly = true)
    fun findStartedAt(): LocalDateTime? = gameClockChangeMapper.findFirst()?.baseGame
}
