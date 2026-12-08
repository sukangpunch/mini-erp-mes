package com.minierp.core.mes.sse.dto.response

import com.minierp.core.master.domain.LineType

/** 공장 화면의 한 줄. 화면은 종류로 그림을 고르고 설비를 받은 순서대로 놓는다(SCR-04). */
data class LineSnapshotResponse(
    val name: String,
    val type: LineType,
    val equipment: List<EquipmentStatusResponse>,
)
