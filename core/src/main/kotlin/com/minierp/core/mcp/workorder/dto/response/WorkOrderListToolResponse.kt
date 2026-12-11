package com.minierp.core.mcp.workorder.dto.response

import com.minierp.core.mes.workorder.dto.internal.WorkOrderProgressDto
import java.time.LocalDate

/** 작업지시 목록 도구의 답. 설비 코드, 시작의 순서다. */
data class WorkOrderListToolResponse(
    val workDate: LocalDate,
    val workOrders: List<WorkOrderToolResponse>,
) {
    companion object {
        fun of(
            workDate: LocalDate,
            rows: List<WorkOrderProgressDto>,
        ) = WorkOrderListToolResponse(
            workDate = workDate,
            workOrders = rows.map(WorkOrderToolResponse::from),
        )
    }
}
