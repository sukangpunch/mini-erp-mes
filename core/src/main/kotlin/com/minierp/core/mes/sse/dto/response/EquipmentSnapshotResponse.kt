package com.minierp.core.mes.sse.dto.response

/**
 * 화면이 붙자마자 받는 공장 전체의 지금 상태(SCR-01). 설비마다의 진척도 함께 싣는다.
 * 공장이 멈추면 매분의 진척이 오지 않으므로, 멈춘 뒤에 붙은 화면도 숫자를 보게 한다(SCR-06-4).
 */
data class EquipmentSnapshotResponse(
    val lines: List<LineSnapshotResponse>,
    val progress: List<EquipmentProgressResponse>,
)
