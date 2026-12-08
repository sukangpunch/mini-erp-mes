package com.minierp.core.mes.production.domain

import com.minierp.core.global.domain.MirrorsTable
import java.math.BigDecimal
import java.time.LocalDateTime

/** 설비가 사이클마다 보내는 원시 기록. 불량 여부와 자재 LOT 는 담지 않는다. */
@MirrorsTable("cycle_log")
data class CycleLog(
    val equipmentId: Long,
    /** 설비마다 계속 올라가는 번호. 설비와 함께 중복을 가린다 */
    val cycleSeq: Long,
    val workOrderId: Long,
    val occurredAt: LocalDateTime,
    val cycleTimeSec: BigDecimal,
    /** 이하 공정값. 조립 설비의 줄은 비어 있다 */
    val barrelTemp: BigDecimal?,
    val moldTemp: BigDecimal?,
    val hopperTemp: BigDecimal?,
    val injectionPressure: BigDecimal?,
    val injectionSpeed: BigDecimal?,
    val fillingTimeSec: BigDecimal?,
    val cushion: BigDecimal?,
)
