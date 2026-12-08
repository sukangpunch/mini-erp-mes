package com.minierp.core.mes.dispatch.dto.internal

import com.fasterxml.jackson.annotation.JsonFormat
import com.fasterxml.jackson.annotation.JsonProperty
import com.minierp.core.mes.dispatch.policy.DispatchMessageCalculator
import java.time.LocalDateTime

/** factory/clock 에 거는 게임 시계. 칸 이름과 모양은 ontology/contracts.md 의 "게임 시계"다. */
data class ClockMessageDto(
    /** 실제 시각 */
    @get:JsonProperty("base_real")
    @get:JsonFormat(pattern = DispatchMessageCalculator.TIME_PATTERN)
    val baseReal: LocalDateTime,

    @get:JsonProperty("base_game")
    @get:JsonFormat(pattern = DispatchMessageCalculator.TIME_PATTERN)
    val baseGame: LocalDateTime,

    @get:JsonProperty("speed")
    val speed: Long,

    @get:JsonProperty("paused")
    val paused: Boolean,
)
