package com.minierp.core.mes.sse.dto.response

import com.minierp.core.mes.workorder.dto.internal.CurrentProgressDto

/** 설비 한 대의 진척. 보일 작업지시가 없으면 work 가 비어 있고 화면은 "작업 없음"을 보인다(SCR-07-3). */
data class EquipmentProgressResponse(
    val code: String,
    val work: WorkProgressResponse?,
) {
    companion object {
        fun of(
            equipmentCode: String,
            current: CurrentProgressDto?,
        ): EquipmentProgressResponse = EquipmentProgressResponse(equipmentCode, current?.let { WorkProgressResponse.of(it) })
    }
}
