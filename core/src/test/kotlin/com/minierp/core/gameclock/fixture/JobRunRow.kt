package com.minierp.core.gameclock.fixture

import java.time.LocalDateTime

/** 테스트가 확인하려고 읽는 경계 일 한 건. 어느 일이 어느 경계에서 몇 번 돌아 어떻게 됐는가. */
data class JobRunRow(
    val jobType: String,
    val dueAt: LocalDateTime,
    val status: String,
    val attemptCount: Long,
)
