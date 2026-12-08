package com.minierp.core.mes.production.domain

import com.minierp.core.global.domain.MirrorsTable
import java.time.LocalDateTime

/** 생산실적. 작업지시와 교대마다 한 줄이고, 사이클 기록과 불량 기록에서 다시 계산한 결과다. */
@MirrorsTable("production_result")
data class ProductionResult(
    val workOrderId: Long,
    val shiftId: Long,
    val cycleCount: Long,
    /** 사이클 수 × 금형의 칸 수 */
    val producedQty: Long,
    val defectQty: Long,
    /** 만든 수량 - 불량 수량 */
    val goodQty: Long,
    val status: ResultStatus,
    val closedAt: LocalDateTime?,
)
