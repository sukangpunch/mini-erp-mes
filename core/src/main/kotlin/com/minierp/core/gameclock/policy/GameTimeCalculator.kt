package com.minierp.core.gameclock.policy

import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.domain.GameClockChange
import java.time.Duration
import java.time.LocalDateTime

/** 게임 시계의 한 줄로 게임 시각을 계산한다(CLK-01, CLK-02). */
object GameTimeCalculator {

    /** 게임 시각 = 기준 게임 시각 + (실제 지금 - 기준 실제 시각) x 배속. 멈췄으면 기준에 머물고, 따라잡는 중이면 실제 시각을 넘지 않는다. */
    fun gameTimeAt(
        change: GameClockChange,
        realNow: LocalDateTime,
    ): LocalDateTime {
        // 서버의 시계가 맞춰지며 잠깐 뒤로 가도 게임 시각이 기준보다 이르지 않게 한다
        val elapsed = Duration.between(change.baseReal, realNow).coerceAtLeast(Duration.ZERO)
        val running = change.baseGame.plus(elapsed.multipliedBy(change.speed))
        return when (change.changeType) {
            ClockChangeType.PAUSE -> change.baseGame
            ClockChangeType.START, ClockChangeType.SPEED, ClockChangeType.RESUME -> running
            // 닿은 뒤로는 실제 시각이 곧 게임 시각이라 배속 1 로 간 것과 같다. 기준이 실제보다 앞서 있으면 기준에서 시작한다
            ClockChangeType.CATCH_UP -> minOf(running, maxOf(realNow, change.baseGame))
        }
    }

    /**
     * 따라잡는 시계가 실제 시각에 닿는 순간. 1000분의 1초에서 올림해, 그 순간의 식이 실제 시각 이상이라 시계가 정확히 실제 시각을 가리키게 한다.
     * 따라잡는 시계가 아니거나 배속이 1 이라 닿지 않으면 null 이다.
     */
    fun meetsRealAt(change: GameClockChange): LocalDateTime? {
        if (change.changeType != ClockChangeType.CATCH_UP) return null
        // 기준이 실제보다 앞서 있으면 실제 시각이 기준에 닿을 때까지 기준에 머문다. 그 전에 배속 1 로 적으면 시각이 뒤로 간다
        if (change.baseGame >= change.baseReal) return change.baseGame
        if (change.speed <= 1) return null
        // 한 실제 초에 (배속 - 1) 초씩 따라잡는다. 시각은 1000분의 1초까지만 적으므로 그 단위로 계산한다
        val behindMillis = Duration.between(change.baseGame, change.baseReal).toMillis()
        return change.baseReal.plus(Duration.ofMillis(Math.ceilDiv(behindMillis, change.speed - 1)))
    }
}
