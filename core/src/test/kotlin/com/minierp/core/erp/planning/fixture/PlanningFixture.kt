package com.minierp.core.erp.planning.fixture

import org.springframework.stereotype.Component

/** 계획이 남긴 생산오더를 읽어 확인한다. 작업지시는 MES 의 WorkOrderFixture 가 읽는다. */
@Component
class PlanningFixture(
    private val mapper: PlanningFixtureMapper,
) {

    /** 생산오더 전부. 수주번호, 줄 번호, 품목 코드의 순서다. */
    fun 생산오더들(): List<ProductionOrderRow> = mapper.findProductionOrders()
}
