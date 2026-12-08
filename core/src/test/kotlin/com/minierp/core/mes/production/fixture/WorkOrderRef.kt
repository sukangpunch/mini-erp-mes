package com.minierp.core.mes.production.fixture

/** 테스트가 사이클과 불량을 넣을 작업지시를 가리키는 값. */
data class WorkOrderRef(
    val workOrderId: Long,
    val equipmentId: Long,
)
