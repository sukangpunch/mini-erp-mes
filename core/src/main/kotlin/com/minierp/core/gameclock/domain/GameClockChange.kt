package com.minierp.core.gameclock.domain

import com.minierp.core.global.domain.MirrorsTable
import java.time.LocalDateTime

/** 게임 시계를 바꾼 기록 하나. 지금의 시계는 마지막 줄이고, 그 줄의 식으로 게임 시각을 계산한다(CLK-01). */
@MirrorsTable("game_clock_change")
data class GameClockChange(
    val gameClockChangeId: Long,
    val changeType: ClockChangeType,
    /** 바꾼 순간의 실제 시각 */
    val baseReal: LocalDateTime,
    /** 바꾼 순간의 게임 시각 */
    val baseGame: LocalDateTime,
    /** 실제 1초에 흐르는 게임 초. 멈춘 줄에도 다시 갈 때의 배속을 적는다 */
    val speed: Long,
)
