package com.minierp.core.mes.production.fixture

/** 공정값 추이의 시나리오 공장에서 테스트가 가리킬 번호들. workOrderD 는 야간의 작업지시, eq18 은 조립 설비다. */
data class ProcessTrendRefs(
    val eq05: Long,
    val eq18: Long,
    val workOrderD: Long,
    val workOrderDNo: String,
)
