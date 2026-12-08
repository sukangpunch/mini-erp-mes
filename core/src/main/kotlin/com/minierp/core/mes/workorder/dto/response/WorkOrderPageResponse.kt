package com.minierp.core.mes.workorder.dto.response

/** 작업지시 목록의 한 쪽. */
data class WorkOrderPageResponse(
    val items: List<WorkOrderSummaryResponse>,
    /** 0 부터 센 쪽 번호 */
    val page: Int,
    val size: Int,
    /** 전체 작업지시의 수 */
    val total: Long,
)
