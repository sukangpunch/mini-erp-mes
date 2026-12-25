package com.minierp.core.mes.workorder.event

/** 승인된 변경안으로 작업지시를 다른 자리로 옮겼다. 설비가 들고 있는 작업지시 목록을 다시 보낸다(WOC-04). */
data class WorkOrderMovedEvent(
    val workOrderId: Long,
)
