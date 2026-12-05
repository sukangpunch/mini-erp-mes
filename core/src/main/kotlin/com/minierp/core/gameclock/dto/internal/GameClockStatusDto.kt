package com.minierp.core.gameclock.dto.internal

import java.time.LocalDateTime

/** 지금의 게임 시계. 같은 순간에 읽은 게임 시각, 멈췄는지, 배속이다. */
data class GameClockStatusDto(
    val gameTime: LocalDateTime,
    val paused: Boolean,
    val speed: Long,
)
