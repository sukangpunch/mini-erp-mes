package com.minierp.core.mcp.equipment.dto.response

import com.minierp.core.master.domain.Line
import com.minierp.core.master.domain.LineType

/** 라인 하나와 그 라인의 설비. 설비는 코드의 순서다. */
data class LineToolResponse(
    val lineName: String,
    val lineType: LineType,
    val equipment: List<EquipmentToolResponse>,
) {
    companion object {
        fun of(
            line: Line,
            equipment: List<EquipmentToolResponse>,
        ) = LineToolResponse(
            lineName = line.lineName,
            lineType = line.lineType,
            equipment = equipment,
        )
    }
}
