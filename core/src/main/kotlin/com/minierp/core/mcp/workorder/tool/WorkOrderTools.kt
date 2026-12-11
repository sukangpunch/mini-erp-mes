package com.minierp.core.mcp.workorder.tool

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.exception.MasterErrorCode.EQUIPMENT_NOT_FOUND
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.mcp.support.parseDate
import com.minierp.core.mcp.support.toolCall
import com.minierp.core.mcp.workorder.dto.response.WorkOrderListToolResponse
import com.minierp.core.mcp.workorder.dto.response.WorkOrderToolResponse
import com.minierp.core.mes.workorder.service.WorkOrderService
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

/**
 * 작업지시를 보는 MCP 도구. 일은 MES 의 공개 창구와 기준정보가 하고, 여기서는 에이전트에게 줄 모양으로만 바꾼다.
 * 이름과 설명은 ontology/contracts.md 의 도구 목록을 따른다.
 */
@Component
class WorkOrderTools(
    private val workOrderService: WorkOrderService,
    private val equipmentService: EquipmentService,
) {

    @McpTool(
        name = "list_work_orders",
        description = "작업일 하나의 작업지시와 진척을 본다. 작업일은 06시부터 다음 날 06시까지이고 새벽은 전날 작업일이다. " +
            "작업지시마다 설비, 금형, 품목, 상태(RELEASED 내려감, RUNNING 진행 중, CLOSED 끝남, CANCELLED 취소), 지시 수량, 계획한 시작과 끝, " +
            "사이클 수, 만든 수량(사이클 수 x 금형의 칸 수), 불량, 양품을 돌려준다. 설비를 주면 그 설비의 것만 본다.",
        annotations = McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = false),
    )
    fun listWorkOrders(
        @McpToolParam(description = "작업일. 예: 2026-12-04", required = true) workDate: String,
        @McpToolParam(description = "설비 코드. 빼면 모든 설비. 예: eq05", required = false) equipmentCode: String?,
    ): WorkOrderListToolResponse = toolCall {
        val date = parseDate("workDate", workDate)
        val equipmentId = equipmentCode?.let {
            equipmentService.findIdByCode(it) ?: throw BusinessException(EQUIPMENT_NOT_FOUND, listOf(it))
        }

        WorkOrderListToolResponse(date, workOrderService.findProgressByWorkDate(date, equipmentId).map(WorkOrderToolResponse::from))
    }
}
