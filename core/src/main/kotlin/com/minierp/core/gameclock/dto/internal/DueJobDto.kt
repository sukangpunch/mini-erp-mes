package com.minierp.core.gameclock.dto.internal

import com.minierp.core.gameclock.domain.JobType
import java.time.LocalDateTime

/** 돌 차례가 된 경계의 일 하나. 일에게는 지금 대신 이 경계의 시각을 준다(CLK-06). */
data class DueJobDto(
    val jobType: JobType,
    val dueAt: LocalDateTime,
)
