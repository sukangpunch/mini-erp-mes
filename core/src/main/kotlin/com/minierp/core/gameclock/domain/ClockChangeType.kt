package com.minierp.core.gameclock.domain

/** 게임 시계를 바꾼 까닭. 값은 스키마의 검사 제약(ck_game_clock_change_change_type)과 같다. */
enum class ClockChangeType {
    START,

    /** 과거에서 따라잡으며 시작. 게임 시각이 실제 시각에 닿는 순간부터 배속 1 로 간다(CLK-02) */
    CATCH_UP,
    SPEED,

    /** 에이전트의 변경안이 승인을 기다리는 동안 */
    PAUSE,
    RESUME,
}
