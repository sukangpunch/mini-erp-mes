package com.minierp.core.mcp.workorder.dto.response

import java.time.LocalDate

/** 작업지시 목록 도구의 답. 설비 코드, 시작의 순서다. */
data class WorkOrderListToolResponse(
    val workDate: LocalDate,
    val workOrders: List<WorkOrderToolResponse>,
)
