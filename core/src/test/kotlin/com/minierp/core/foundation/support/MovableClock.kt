package com.minierp.core.foundation.support

import com.minierp.core.global.config.ClockConfig
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** 테스트가 옮기는 실제 시계. 게임 시계에 끼워 실제 시간이 흐른 것처럼 만든다. */
class MovableClock(private var now: LocalDateTime) : Clock() {

    fun moveTo(at: LocalDateTime) {
        now = at
    }

    override fun getZone(): ZoneId = ClockConfig.ZONE

    override fun withZone(zone: ZoneId): Clock = this

    override fun instant(): Instant = now.atZone(ClockConfig.ZONE).toInstant()
}
