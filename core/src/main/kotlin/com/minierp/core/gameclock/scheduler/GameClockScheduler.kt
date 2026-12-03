package com.minierp.core.gameclock.scheduler

import com.minierp.core.gameclock.facade.ScheduledJobFacade
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.time.LocalDateTime

/** 경비원을 실제 1초마다 깨운다. 앞의 깨움이 끝난 뒤 1초를 쉬므로 두 깨움이 겹치지 않는다. 시계를 끈 환경(테스트)에서는 만들지 않는다. */
@Component
@EnableScheduling
@ConditionalOnProperty(name = ["minierp.clock.enabled"], havingValue = "true")
class GameClockScheduler(
    private val scheduledJobFacade: ScheduledJobFacade,
) {

    // 매분 실적을 마지막으로 돌린 게임의 분. 다시 켜면 비어 있어 한 번 더 돈다
    private var lastRecalculatedMinute: LocalDateTime? = null

    @Scheduled(fixedDelay = WAKE_INTERVAL_MILLIS)
    fun wake() {
        lastRecalculatedMinute = scheduledJobFacade.wake(lastRecalculatedMinute).recalculatedMinute
    }

    companion object {
        private const val WAKE_INTERVAL_MILLIS = 1_000L
    }
}
