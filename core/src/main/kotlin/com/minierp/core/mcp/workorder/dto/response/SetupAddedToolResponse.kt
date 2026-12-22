package com.minierp.core.mcp.workorder.dto.response

import com.minierp.core.mes.workorder.dto.internal.SetupAddedDto

/** 옮긴 작업 때문에 계획에 없던 셋업이 생기는 작업지시. 그 작업지시의 시각은 고치지 않아 실제로는 셋업만큼 늦어진다. */
data class SetupAddedToolResponse(
    val workOrderNo: String,
    val equipmentCode: String,
) {
    companion object {
        fun from(row: SetupAddedDto) = SetupAddedToolResponse(row.workOrderNo, row.equipmentCode)
    }
}
