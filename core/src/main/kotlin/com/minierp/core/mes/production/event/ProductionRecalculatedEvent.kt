package com.minierp.core.mes.production.event

import java.time.LocalDateTime

/** 진행 중인 작업지시의 실적을 그 시각으로 모두 다시 셌다. 공장 화면이 설비마다의 진척을 다시 읽는다(SCR-06-1). */
data class ProductionRecalculatedEvent(
    val recalculatedAt: LocalDateTime,
)
