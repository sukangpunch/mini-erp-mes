package com.minierp.core.mes.sse.dto.response

/** 매분 실적을 다시 센 뒤에 보내는 설비 전부의 진척(SCR-06-1). 설비 코드의 순서다. */
data class ProgressSummaryResponse(
    val equipment: List<EquipmentProgressResponse>,
)
