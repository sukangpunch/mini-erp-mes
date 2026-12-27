package com.minierp.core.mes.material.domain

import com.minierp.core.global.domain.MirrorsTable
import java.math.BigDecimal
import java.time.LocalDateTime

/** 어느 설비에 어느 LOT 를 언제 얼마나 부었는가. 작업지시가 아니라 설비에 붙는다. 사이클과 LOT 는 시각 범위로 잇는다. */
@MirrorsTable("material_charge")
data class MaterialCharge(
    val chargeId: Long,
    val equipmentId: Long,
    /** 설비마다 올라가는 투입 보고 번호. 설비와 함께 중복을 가린다 */
    val chargeSeq: Long,
    val lotId: Long,
    val qty: BigDecimal,
    val chargedAt: LocalDateTime,
)
