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

    // 카드에서 본 것이 실행된 것과 같도록 기다리는 동안 수주와 공장 켜기를 받지 않는다(CNF-03)
    CONFIRMATION_WAITING(HttpStatus.CONFLICT, "GAME_CLOCK_CONFIRMATION_WAITING", "계획이나 출하의 확인을 기다리는 중입니다"),

    // 경계의 일이 도는 동안 받으면 그 일에 들어갈지가 때에 따라 갈리고, 경비원이 끝난 뒤 시계를 되돌린다(CNF-03-3)
    BOUNDARY_RUNNING(HttpStatus.CONFLICT, "GAME_CLOCK_BOUNDARY_RUNNING", "계획이나 마감, 출하가 도는 중입니다. 잠시 뒤에 다시 해 주세요"),

    NO_CONFIRMATION_WAITING(HttpStatus.NOT_FOUND, "GAME_CLOCK_NO_CONFIRMATION_WAITING", "확인을 기다리는 계획이나 출하가 없습니다"),
}
