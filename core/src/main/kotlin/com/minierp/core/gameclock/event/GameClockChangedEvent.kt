package com.minierp.core.gameclock.event

/** 게임 시계를 바꾼 줄이 저장됐다. 설비에 시계를 다시 거는 쪽이 커밋 뒤에 듣는다(PUB-01). */
data class GameClockChangedEvent(
    val gameClockChangeId: Long,
)
