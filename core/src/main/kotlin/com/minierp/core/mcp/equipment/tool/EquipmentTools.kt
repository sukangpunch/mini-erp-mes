package com.minierp.core.mcp.equipment.tool

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.exception.CommonErrorCode.INVALID_REQUEST
import com.minierp.core.master.domain.WorkDay
import com.minierp.core.master.exception.MasterErrorCode.EQUIPMENT_NOT_FOUND
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.master.service.LineService
import com.minierp.core.mcp.equipment.dto.response.EquipmentListToolResponse
import com.minierp.core.mcp.equipment.dto.response.EquipmentToolResponse
import com.minierp.core.mcp.equipment.dto.response.LineToolResponse
import com.minierp.core.mcp.equipment.dto.response.StatusChangeToolResponse
import com.minierp.core.mcp.equipment.dto.response.StatusHistoryToolResponse
import com.minierp.core.mcp.support.parseDateTime
import com.minierp.core.mcp.support.toolCall
import com.minierp.core.mes.production.service.EquipmentStatusLogService
import com.minierp.core.mes.workorder.service.WorkOrderService
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Duration
import java.time.LocalDateTime

/**
 * 설비를 보는 MCP 도구. 일은 MES 의 공개 창구와 기준정보가 하고, 여기서는 에이전트에게 줄 모양으로만 바꾼다.
 * 이름과 설명은 ontology/contracts.md 의 도구 목록을 따른다.
 */
@Component
class EquipmentTools(
    private val equipmentStatusLogService: EquipmentStatusLogService,
    private val workOrderService: WorkOrderService,
    private val equipmentService: EquipmentService,
    private val lineService: LineService,

    private val clock: Clock,
) {

    @McpTool(
        name = "list_equipment",
        description = "공장의 라인과 설비를 모두 본다. 설비마다 지금 상태(RUNNING 가동, IDLE 대기, SETUP 금형 교체, DOWN 고장, OFF 꺼짐), " +
            "그 상태가 시작된 게임 시각, 멈춘 까닭, 걸린 작업지시(번호, 상태, 품목, 지시 수량, 만든 수량)를 돌려준다. " +
            "작업지시의 상태가 RUNNING 이면 도는 중이고, RELEASED 면 도는 것이 없어 그 작업일에 다음으로 할 것이며 아직 시작 전이다. " +
            "상태 기록이 없는 설비는 상태가 비어 있다.",
        annotations = McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = false),
    )
    fun listEquipment(): EquipmentListToolResponse = toolCall {
        val at = LocalDateTime.now(clock)
        // 새벽은 전날 작업일이다
        val workDate = WorkDay.dateOf(at)
        val equipmentIdToCurrent = equipmentStatusLogService.findCurrent().associateBy { it.equipmentId }
        val equipmentIdToProgress = workOrderService.findCurrentProgress(workDate).associateBy { it.equipmentId }
        val lineIdToEquipment = equipmentService.findAll().groupBy { it.lineId }

        EquipmentListToolResponse(
            at = at,
            workDate = workDate,
            lines = lineService.findAll().map { line ->
                LineToolResponse(
                    line.lineName,
                    line.lineType,
                    lineIdToEquipment[line.lineId].orEmpty().map {
                        EquipmentToolResponse.of(it, equipmentIdToCurrent[it.equipmentId], equipmentIdToProgress[it.equipmentId])
                    },
                )
            },
        )
    }

    @McpTool(
        name = "get_equipment_status_history",
        description = "설비 하나의 상태 변화와 멈춘 까닭을 게임 시각의 구간으로 본다. 구간에 조금이라도 걸친 상태를 시작의 순서로 돌려준다. " +
            "끝이 비어 있는 상태가 지금 상태다. 구간은 7일을 넘을 수 없다.",
        annotations = McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = false),
    )
    fun getEquipmentStatusHistory(
        @McpToolParam(description = "설비 코드. 예: eq05", required = true) equipmentCode: String,
        @McpToolParam(description = "구간의 시작(포함), 게임 시각. 예: 2026-12-04T06:00", required = true) from: String,
        @McpToolParam(description = "구간의 끝(포함하지 않음), 게임 시각. 예: 2026-12-04T18:00", required = true) to: String,
    ): StatusHistoryToolResponse = toolCall {
        val fromAt = parseDateTime("from", from)
        val toAt = parseDateTime("to", to)
        validateRange(fromAt, toAt)
        val equipmentId = equipmentService.findIdByCode(equipmentCode) ?: throw BusinessException(EQUIPMENT_NOT_FOUND, listOf(equipmentCode))

        StatusHistoryToolResponse(
            equipmentCode = equipmentCode,
            from = fromAt,
            to = toAt,
            changes = equipmentStatusLogService.findBetween(equipmentId, fromAt, toAt).map(StatusChangeToolResponse::from),
        )
    }

    // 한 번에 많은 줄을 돌려주지 않는다. 더 긴 기간은 나눠 부르게 한다
    private fun validateRange(
        from: LocalDateTime,
        to: LocalDateTime,
    ) {
        if (!to.isAfter(from)) throw BusinessException(INVALID_REQUEST, listOf("to 는 from 보다 늦어야 합니다"))
        if (Duration.between(from, to) > MAX_RANGE) throw BusinessException(INVALID_REQUEST, listOf("구간은 7일을 넘을 수 없습니다"))
    }

    companion object {
        private val MAX_RANGE: Duration = Duration.ofDays(7)
    }
}
