package com.minierp.core.mcp.workorder.dto.response

import com.minierp.core.mes.workorder.dto.internal.WorkOrderPlaceDto
import java.time.LocalDate
import java.time.LocalDateTime

/** 작업지시가 놓인 자리. 시작은 셋업이 있으면 셋업을 시작하는 시각이다. */
data class WorkOrderPlaceToolResponse(
    val equipmentCode: String,
    val workDate: LocalDate,
    val startAt: LocalDateTime,
    val endAt: LocalDateTime,
) {
    companion object {
        fun from(place: WorkOrderPlaceDto) = WorkOrderPlaceToolResponse(place.equipmentCode, place.workDate, place.startAt, place.endAt)
    }
}
