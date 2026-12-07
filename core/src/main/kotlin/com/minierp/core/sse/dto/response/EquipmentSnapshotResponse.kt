package com.minierp.core.sse.dto.response

/** 화면이 붙자마자 받는 공장 전체의 지금 상태(SCR-01). */
data class EquipmentSnapshotResponse(
    val lines: List<LineSnapshotResponse>,
)
