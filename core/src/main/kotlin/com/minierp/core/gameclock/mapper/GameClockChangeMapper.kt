package com.minierp.core.gameclock.mapper

import com.minierp.core.gameclock.domain.GameClockChange
import org.apache.ibatis.annotations.Mapper

@Mapper
interface GameClockChangeMapper {

    /** 시계를 바꾼 기록의 번호를 시퀀스에서 먼저 받는다. */
    fun findNextGameClockChangeId(): Long

    fun insertGameClockChange(change: GameClockChange)

    /** 지금의 시계. 줄이 없으면(아직 시작하지 않음) null 이다. */
    fun findLatest(): GameClockChange?

    /** 시계가 시작한 줄. 한 번도 돌지 않은 경계의 일은 이 시각부터 돈다. 줄이 없으면 null 이다. */
    fun findFirst(): GameClockChange?
}
