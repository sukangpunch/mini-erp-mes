package com.minierp.core.mes.production.dto.internal

import java.math.BigDecimal
import java.time.LocalDateTime

/**
 * 공정값 추이의 한 줄. 사이클이 있는 칸 하나이거나, bucketStart 가 비어 있으면 기간 전체다(PTR-06).
 * 공정값마다 평균(소수 둘째 자리로 반올림), 최소, 최대이고 값이 없는 사이클뿐이면 비어 있다(PTR-05).
 */
data class ProcessTrendRowDto(
    val bucketStart: LocalDateTime?,
    val cycleCount: Long,
    val cycleTimeSecAvg: BigDecimal?,
    val cycleTimeSecMin: BigDecimal?,
    val cycleTimeSecMax: BigDecimal?,
    val barrelTempAvg: BigDecimal?,
    val barrelTempMin: BigDecimal?,
    val barrelTempMax: BigDecimal?,
    val moldTempAvg: BigDecimal?,
    val moldTempMin: BigDecimal?,
    val moldTempMax: BigDecimal?,
    val hopperTempAvg: BigDecimal?,
    val hopperTempMin: BigDecimal?,
    val hopperTempMax: BigDecimal?,
    val injectionPressureAvg: BigDecimal?,
    val injectionPressureMin: BigDecimal?,
    val injectionPressureMax: BigDecimal?,
    val injectionSpeedAvg: BigDecimal?,
    val injectionSpeedMin: BigDecimal?,
    val injectionSpeedMax: BigDecimal?,
    val fillingTimeSecAvg: BigDecimal?,
    val fillingTimeSecMin: BigDecimal?,
    val fillingTimeSecMax: BigDecimal?,
    val cushionAvg: BigDecimal?,
    val cushionMin: BigDecimal?,
    val cushionMax: BigDecimal?,
)
