package com.minierp.core.mcp.workorder.tool

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.exception.MasterErrorCode.EQUIPMENT_NOT_FOUND
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.mcp.support.parseDate
import com.minierp.core.mcp.support.toolCall
import com.minierp.core.mcp.workorder.dto.response.WorkOrderChangePreviewToolResponse
import com.minierp.core.mcp.workorder.dto.response.WorkOrderListToolResponse
import com.minierp.core.mes.workorder.service.WorkOrderChangeService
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
    private val workOrderChangeService: WorkOrderChangeService,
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

        WorkOrderListToolResponse.of(date, workOrderService.findProgressByWorkDate(date, equipmentId))
    }

    @McpTool(
        name = "preview_work_order_change",
        description = "시작하지 않은 작업지시(RELEASED)를 다른 설비나 다른 작업일로 옮겼을 때를 계산만 한다. 아무것도 바꾸지 않는다. " +
            "옮긴 작업지시는 그 설비의 그 작업일 마지막 작업 뒤에 붙고, 시작과 끝은 core 가 사이클 타임과 셋업으로 정한다. " +
            "그날 도는 작업이 계획보다 늦으면 남은 양으로 그 끝을 어림하고, 그 뒤에 기다리는 작업도 늦은 만큼 밀린 것으로 본다. " +
            "옮기기 전과 뒤의 자리, 셋업이 드는지, 사출을 옮겨 성형품을 기다리게 되는 조립, 계획에 없던 셋업이 생기는 다른 작업지시(시각은 그대로), " +
            "수주 줄의 납기와 넘길 위험을 돌려준다. " +
            "작업일 안에 다 찍지 못하거나, 금형이 그 시간에 다른 설비에 있거나, 조립을 원래 날짜보다 앞당기면서 사출의 다음 근무일보다 앞으로 옮기면 오류다.",
        annotations = McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = false),
    )
    fun previewWorkOrderChange(
        @McpToolParam(description = "옮길 작업지시 번호. 예: WO-20261204-12", required = true) workOrderNo: String,
        @McpToolParam(description = "옮겨 갈 설비 코드. 같은 설비에서 작업일만 바꿔도 된다. 예: eq05", required = true) toEquipmentCode: String,
        @McpToolParam(description = "옮겨 갈 작업일. 예: 2026-12-04", required = true) toWorkDate: String,
    ): WorkOrderChangePreviewToolResponse = toolCall {
        val date = parseDate("toWorkDate", toWorkDate)

        WorkOrderChangePreviewToolResponse.from(workOrderChangeService.preview(workOrderNo, toEquipmentCode, date))
    }
}
