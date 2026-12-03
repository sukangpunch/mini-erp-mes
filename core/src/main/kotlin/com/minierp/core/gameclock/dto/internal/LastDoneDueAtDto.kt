package com.minierp.core.gameclock.dto.internal

import com.minierp.core.gameclock.domain.JobType
import java.time.LocalDateTime

/** 한 일이 끝낸 마지막 경계. 깨어나면 그다음 경계부터 돈다. */
data class LastDoneDueAtDto(
    val jobType: JobType,
    val dueAt: LocalDateTime,
)
