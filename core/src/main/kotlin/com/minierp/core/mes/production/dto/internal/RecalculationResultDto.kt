package com.minierp.core.mes.production.dto.internal

/** 진행 중인 작업지시를 다시 계산한 결과. 저장하지 않고 돌려주기만 한다. */
data class RecalculationResultDto(
    val recalculatedCount: Int,
    val failed: List<FailedWorkOrderDto>,
)
