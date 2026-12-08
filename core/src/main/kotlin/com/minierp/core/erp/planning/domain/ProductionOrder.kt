package com.minierp.core.erp.planning.domain

import com.minierp.core.global.domain.MirrorsTable
import java.time.LocalDate

/** 생산오더. 무엇을 몇 개 만들 것인가. 수주 줄 하나만 가리킨다. */
@MirrorsTable("production_order")
data class ProductionOrder(
    val productionOrderId: Long,
    val productionOrderNo: String,
    val salesOrderLineId: Long,
    /** 사출의 생산오더는 그것을 쓰는 조립의 생산오더를 가리킨다. 조립의 것은 비어 있다 */
    val parentProductionOrderId: Long?,
    val itemId: Long,
    /** 필요한 양품의 수 */
    val requiredQty: Long,
    /** 지시 수량 = 필요 수량 ÷ 금형의 예상 수율 */
    val plannedQty: Long,
    val dueDate: LocalDate,
    val status: ProductionOrderStatus,
)
