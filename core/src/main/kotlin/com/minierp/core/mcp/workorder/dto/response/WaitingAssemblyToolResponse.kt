package com.minierp.core.mcp.workorder.dto.response

import com.minierp.core.mes.workorder.dto.internal.WaitingAssemblyDto
import java.time.LocalDate

/** 사출을 옮겨 성형품을 기다리게 되는 조립. 조립은 그대로 두고 마감이 성형품을 기다린다. */
data class WaitingAssemblyToolResponse(
    val workOrderNo: String,
    val equipmentCode: String,
    val workDate: LocalDate,
) {
    companion object {
        fun from(row: WaitingAssemblyDto) = WaitingAssemblyToolResponse(row.workOrderNo, row.equipmentCode, row.workDate)
    }
}
