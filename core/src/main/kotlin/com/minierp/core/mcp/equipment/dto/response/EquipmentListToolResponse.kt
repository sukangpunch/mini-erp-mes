package com.minierp.core.mcp.equipment.dto.response

import java.time.LocalDate
import java.time.LocalDateTime

/** 설비 목록 도구의 답. 언제의 모습인지(게임 시각과 작업일)를 함께 준다. 새벽은 전날 작업일이다. */
data class EquipmentListToolResponse(
    val at: LocalDateTime,
    val workDate: LocalDate,
    val lines: List<LineToolResponse>,
) {
    companion object {
        fun of(
            at: LocalDateTime,
            workDate: LocalDate,
            lines: List<LineToolResponse>,
        ) = EquipmentListToolResponse(
            at = at,
            workDate = workDate,
            lines = lines,
        )
    }
}
