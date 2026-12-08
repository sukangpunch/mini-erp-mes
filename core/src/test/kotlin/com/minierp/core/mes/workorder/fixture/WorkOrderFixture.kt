package com.minierp.core.mes.workorder.fixture

import org.springframework.stereotype.Component

/** 계획과 실적이 남긴 작업지시를 읽어 확인한다. */
@Component
class WorkOrderFixture(
    private val mapper: WorkOrderFixtureMapper,
) {

    /** 작업지시 전부. 시작하는 시각의 순서다. */
    fun 작업지시들(): List<WorkOrderRow> = mapper.findWorkOrders()
}
