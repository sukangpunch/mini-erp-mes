package com.minierp.core.mes.sse.dto.response

import com.minierp.core.mes.workorder.dto.internal.CurrentProgressDto

/**
 * 설비 한 대가 지금 하는 작업지시의 진척(SCR-06). 만든 수량과 지시 수량은 DB 의 실적을 그대로 싣는다.
 * 화면은 같은 작업지시에서 사이클 수가 늘면 금형을 움직인다.
 */
data class WorkProgressResponse(
    val workOrderNo: String,
    val itemCode: String,
    val producedQty: Long,
    val plannedQty: Long,
    val cycleCount: Long,
) {
    companion object {
        fun of(current: CurrentProgressDto): WorkProgressResponse =
            WorkProgressResponse(current.workOrderNo, current.itemCode, current.producedQty, current.plannedQty, current.cycleCount)
    }
}
