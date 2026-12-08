package com.minierp.core.mes.collector.dto.internal

import com.fasterxml.jackson.annotation.JsonProperty
import java.math.BigDecimal

/** 사이클 메시지의 공정값. 키는 cycle_log 의 칸 이름과 같다. */
data class CycleValuesDto(
    @JsonProperty("barrel_temp")
    val barrelTemp: BigDecimal,

    @JsonProperty("mold_temp")
    val moldTemp: BigDecimal,

    @JsonProperty("hopper_temp")
    val hopperTemp: BigDecimal,

    @JsonProperty("injection_pressure")
    val injectionPressure: BigDecimal,

    @JsonProperty("injection_speed")
    val injectionSpeed: BigDecimal,

    @JsonProperty("filling_time_sec")
    val fillingTimeSec: BigDecimal,

    @JsonProperty("cushion")
    val cushion: BigDecimal,
)
