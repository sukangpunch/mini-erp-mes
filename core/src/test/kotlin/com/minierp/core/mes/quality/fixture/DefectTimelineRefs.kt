package com.minierp.core.mes.quality.fixture

/** 불량 시간대의 시나리오 공장에서 테스트가 가리킬 번호들. workOrderD 는 늦게 찾은 불량이 있는 작업지시다. */
data class DefectTimelineRefs(
    val eq03: Long,
    val eq05: Long,
    val workOrderD: Long,
    val workOrderDNo: String,
)
