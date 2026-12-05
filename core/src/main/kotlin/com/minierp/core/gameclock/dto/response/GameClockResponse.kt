package com.minierp.core.gameclock.dto.response

import com.minierp.core.gameclock.dto.internal.GameClockStatusDto
import java.time.LocalDateTime

/** 지금의 게임 시계. 멈춰 있으면 게임 시각이 그대로다. */
data class GameClockResponse(
    val gameTime: LocalDateTime,
    val paused: Boolean,
    val speed: Long,
) {
    companion object {
        fun from(status: GameClockStatusDto) = GameClockResponse(status.gameTime, status.paused, status.speed)
    }
}
