package com.minierp.core.mcp.material.tool

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.exception.CommonErrorCode.INVALID_REQUEST
import com.minierp.core.master.exception.MasterErrorCode.EQUIPMENT_NOT_FOUND
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.mcp.material.dto.response.MaterialChargesToolResponse
import com.minierp.core.mcp.support.parseDateTime
import com.minierp.core.mcp.support.toolCall
import com.minierp.core.mes.material.service.MaterialChargeService
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component
import java.time.Duration
import java.time.LocalDateTime

/**
 * 자재 투입을 보는 MCP 도구. 일은 MES 의 공개 창구와 기준정보가 하고, 여기서는 에이전트에게 줄 모양으로만 바꾼다.
 * 이름과 설명은 ontology/contracts.md 의 도구 목록을 따른다. 시나리오는 docs/domain/scenarios/material-charges.md 다.
 */
@Component
class MaterialTools(
    private val materialChargeService: MaterialChargeService,
    private val equipmentService: EquipmentService,
) {

    @McpTool(
        name = "get_material_charges",
        description = "설비 하나에 게임 시각의 구간 동안 부은 자재 LOT 를 본다. 부은 시각, 자재, LOT 번호, 양(kg), 그 LOT 의 공급사와 입고 시각을 " +
            "부은 시각의 순서로 돌려준다. 자재마다 구간 시작 전 24시간 안의 마지막 투입 하나를 beforeRange 를 true 로 함께 준다. " +
            "같은 호퍼(수지끼리, 마스터배치끼리)에서는 그 가운데 가장 늦게 부은 것이 구간이 시작될 때 호퍼에 들어 있던 LOT 이다. " +
            "received 가 false 인 LOT 는 입고 기록이 없어 공급사와 입고 시각이 비어 있다. 구간은 7일을 넘을 수 없다.",
        annotations = McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = false),
    )
    fun getMaterialCharges(
        @McpToolParam(description = "설비 코드. 예: eq05", required = true) equipmentCode: String,
        @McpToolParam(description = "구간의 시작(포함), 게임 시각. 예: 2026-12-04T06:00", required = true) from: String,
        @McpToolParam(description = "구간의 끝(포함하지 않음), 게임 시각. 예: 2026-12-04T18:00", required = true) to: String,
    ): MaterialChargesToolResponse = toolCall {
        val fromAt = parseDateTime("from", from)
        val toAt = parseDateTime("to", to)
        validateRange(fromAt, toAt)
        val equipmentId = equipmentService.findIdByCode(equipmentCode) ?: throw BusinessException(EQUIPMENT_NOT_FOUND, listOf(equipmentCode))

        MaterialChargesToolResponse.of(equipmentCode, fromAt, toAt, materialChargeService.findLines(equipmentId, fromAt, toAt))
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
