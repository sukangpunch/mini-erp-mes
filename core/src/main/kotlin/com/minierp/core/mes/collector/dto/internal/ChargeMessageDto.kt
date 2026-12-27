package com.minierp.core.mes.collector.dto.internal

import com.fasterxml.jackson.annotation.JsonProperty
import java.math.BigDecimal
import java.time.LocalDateTime

/** factory/{설비}/charge 로 온 자재 투입. 칸 이름과 모양은 ontology/contracts.md 의 "자재 투입"이다. */
data class ChargeMessageDto(
    /** 설비 코드 */
    @JsonProperty("equipment")
    val equipment: String,

    @JsonProperty("seq")
    val seq: Long,

    /** 부은 게임 시각 */
    @JsonProperty("at")
    val at: LocalDateTime,

    /** 원자재의 품목 코드 */
    @JsonProperty("material")
    val material: String,

    /** LOT 번호 */
    @JsonProperty("lot")
    val lot: String,

    /** 부은 양 */
    @JsonProperty("kg")
    val kg: BigDecimal,
)
