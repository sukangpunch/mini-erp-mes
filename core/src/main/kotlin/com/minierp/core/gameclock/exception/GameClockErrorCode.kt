package com.minierp.core.gameclock.exception

import com.minierp.core.global.exception.ErrorCode
import org.springframework.http.HttpStatus

/** 게임 시계의 오류 코드. */
enum class GameClockErrorCode(
    override val status: HttpStatus,
    override val code: String,
    override val message: String,
) : ErrorCode {
    // 따라잡는 동안 멈추면 다시 간 줄이 실제 시각을 넘어 미래로 달려간다(CLK-02-3)
    CLOCK_CATCHING_UP(HttpStatus.UNPROCESSABLE_ENTITY, "GAME_CLOCK_CATCHING_UP", "따라잡는 동안에는 공장을 멈출 수 없습니다"),
}
