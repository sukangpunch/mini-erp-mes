package com.minierp.core.global.config

import com.minierp.core.gameclock.service.GameClockChangeService
import com.minierp.core.gameclock.support.ClockHold
import com.minierp.core.gameclock.support.GameClock
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * "지금"을 알려 주는 시계. 코드는 LocalDateTime.now() 를 직접 부르지 않고 이 시계에 묻는다.
 * 이 시계는 게임 시계다. core 가 실제 시간에 배속을 곱해 돌리고, 계획과 실적과 출하는 고치지 않아도 게임 시각을 받는다(CLK-01).
 * 테스트는 이 자리에 멈춘 시계를 끼워 날짜에 따라 달라지는 규칙을 확인한다.
 */
@Configuration
class ClockConfig {

    @Bean
    fun clock(
        gameClockChangeService: GameClockChangeService,

        @Value("\${minierp.clock.enabled}") enabled: Boolean,
        @Value("\${minierp.clock.speed}") speed: Long,
        @Value("\${minierp.clock.catch-up-months}") catchUpMonths: Long,
        @Value("\${minierp.clock.catch-up-speed}") catchUpSpeed: Long,
        @Value("\${minierp.clock.start-paused}") startPaused: Boolean,
        @Value("\${minierp.clock.start-at:}") startAt: String,

        holds: ObjectProvider<ClockHold>,
    ): GameClock = GameClock(
        gameClockChangeService,
        Clock.system(ZONE),
        autoStart = enabled,
        speed,
        catchUpMonths,
        catchUpSpeed,
        startPaused,
        // 비워 두면 켤 때의 실제 시각에서 시작한다
        startAt.takeIf { it.isNotBlank() }?.let { LocalDateTime.parse(it) },
        // 붙잡는 손(변경안)은 시계를 쓰는 빈이라 만들 때가 아니라 물을 때 찾는다
        holds = { holds.orderedStream().toList() },
    )

    companion object {
        // 공장이 하나이고 교대와 작업일이 현장의 하루를 기준으로 돈다.
        val ZONE: ZoneId = ZoneId.of("Asia/Seoul")
    }
}
