package com.minierp.core.mes.dispatch.dto.internal

import com.fasterxml.jackson.annotation.JsonFormat
import com.fasterxml.jackson.annotation.JsonProperty
import com.minierp.core.mes.dispatch.policy.DispatchMessageCalculator
import java.time.LocalDateTime

/** factory/{설비}/order 에 거는 작업지시 목록. 칸 이름과 모양은 ontology/contracts.md 의 "작업지시 목록"이다. */
data class OrderListMessageDto(
    /** 설비 코드 */
    @get:JsonProperty("equipment")
    val equipment: String,

    @get:JsonProperty("published_at")
    @get:JsonFormat(pattern = DispatchMessageCalculator.TIME_PATTERN)
    val publishedAt: LocalDateTime,

    @get:JsonProperty("valid_until")
    @get:JsonFormat(pattern = DispatchMessageCalculator.TIME_PATTERN)
    val validUntil: LocalDateTime,

    @get:JsonProperty("orders")
    val orders: List<OrderMessageDto>,
)
