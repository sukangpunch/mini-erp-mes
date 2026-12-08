package com.minierp.core.mes.collector.dto.internal

import com.fasterxml.jackson.annotation.JsonProperty
import java.time.LocalDateTime

/** factory/{설비}/cycle 로 온 사이클. 칸 이름과 모양은 ontology/contracts.md 의 "사이클"이다. */
data class CycleMessageDto(
    /** 설비 코드 */
    @JsonProperty("equipment")
    val equipment: String,

    @JsonProperty("seq")
    val seq: Long,

    /** 찍은 게임 시각 */
    @JsonProperty("at")
    val at: LocalDateTime,

    /** 작업지시 번호 */
    @JsonProperty("work_order")
    val workOrder: String,

    @JsonProperty("cycle_time_ms")
    val cycleTimeMs: Long,

    /** 사출의 공정값. 조립 설비는 null 이다 */
    @JsonProperty("values")
    val values: CycleValuesDto?,
)
