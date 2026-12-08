package com.minierp.core.erp.planning.dto.internal

import java.time.LocalDate

/** 새로 만들 생산오더 하나. 번호는 생산오더 서비스가 매긴다. */
data class NewProductionOrderDto(
    val salesOrderLineId: Long,
    /** 사출의 생산오더면 그것을 쓰는 조립의 생산오더. 조립의 것이면 null */
    val parentProductionOrderId: Long?,
    val itemId: Long,
    val requiredQty: Long,
    val plannedQty: Long,
    val dueDate: LocalDate,
)
