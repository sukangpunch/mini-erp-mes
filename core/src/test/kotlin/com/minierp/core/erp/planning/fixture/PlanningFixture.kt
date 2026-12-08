package com.minierp.core.erp.planning.fixture

import org.springframework.stereotype.Component

/** 계획이 남긴 것을 읽어 확인한다. */
@Component
class PlanningFixture(
    private val mapper: PlanningFixtureMapper,
) {

    /** 생산오더 전부. 수주번호, 줄 번호, 품목 코드의 순서다. */
    fun 생산오더들(): List<ProductionOrderRow> = mapper.findProductionOrders()

    /** 작업지시 전부. 시작하는 시각의 순서다. */
    fun 작업지시들(): List<WorkOrderRow> = mapper.findWorkOrders()
}
