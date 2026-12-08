package com.minierp.core.mes.collector.dto.internal

import com.fasterxml.jackson.annotation.JsonProperty
import com.minierp.core.mes.production.domain.EquipmentStatus
import java.time.LocalDateTime

/** factory/{설비}/status 로 온 상태 변화. 칸 이름과 모양은 ontology/contracts.md 의 "설비 상태"다. */
data class StatusMessageDto(
    /** 설비 코드 */
    @JsonProperty("equipment")
    val equipment: String,

    @JsonProperty("seq")
    val seq: Long,

    /** 바뀐 게임 시각 */
    @JsonProperty("at")
    val at: LocalDateTime,

    @JsonProperty("status")
    val status: EquipmentStatus,

    /** 정지 사유. 멈춘 상태일 때만 있다 */
    @JsonProperty("reason")
    val reason: String?,
)
