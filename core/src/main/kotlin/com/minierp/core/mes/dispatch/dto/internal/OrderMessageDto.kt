package com.minierp.core.mes.dispatch.dto.internal

import com.fasterxml.jackson.annotation.JsonFormat
import com.fasterxml.jackson.annotation.JsonProperty
import com.minierp.core.mes.dispatch.policy.DispatchMessageCalculator
import java.time.LocalDateTime

/** 작업지시 목록의 한 줄. */
data class OrderMessageDto(
    /** 작업지시 번호 */
    @get:JsonProperty("work_order")
    val workOrder: String,

    /** 금형 코드 */
    @get:JsonProperty("mold")
    val mold: String,

    /** 품목 코드 */
    @get:JsonProperty("item")
    val item: String,

    @get:JsonProperty("qty")
    val qty: Long,

    @get:JsonProperty("start_at")
    @get:JsonFormat(pattern = DispatchMessageCalculator.TIME_PATTERN)
    val startAt: LocalDateTime,

    @get:JsonProperty("end_at")
    @get:JsonFormat(pattern = DispatchMessageCalculator.TIME_PATTERN)
    val endAt: LocalDateTime,
)
