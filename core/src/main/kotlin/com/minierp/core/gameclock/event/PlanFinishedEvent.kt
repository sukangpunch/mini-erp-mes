package com.minierp.core.gameclock.event

import java.time.LocalDateTime

/** 그 경계의 계획이 끝났다. 설비마다 작업지시 목록을 거는 쪽이 듣는다(PUB-02). */
data class PlanFinishedEvent(
    val dueAt: LocalDateTime,
)
