package com.minierp.core.mcp.defect.tool

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.exception.CommonErrorCode.INVALID_REQUEST
import com.minierp.core.master.exception.MasterErrorCode.EQUIPMENT_NOT_FOUND
import com.minierp.core.master.exception.MasterErrorCode.ITEM_NOT_FOUND
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.master.service.ItemService
import com.minierp.core.mcp.defect.dto.response.DefectSummaryToolResponse
import com.minierp.core.mcp.support.parseDate
import com.minierp.core.mcp.support.toolCall
import com.minierp.core.mes.quality.domain.DefectGroupBy
import com.minierp.core.mes.quality.service.DefectRecordService
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 불량을 보는 MCP 도구. 집계는 MES 의 품질 업무가 DB 에서 하고, 여기서는 입력을 읽고 에이전트에게 줄 모양으로만 바꾼다.
 * 이름과 설명은 ontology/contracts.md 의 도구 목록을 따른다.
 */
@Component
class DefectTools(
    private val defectRecordService: DefectRecordService,
    private val equipmentService: EquipmentService,
    private val itemService: ItemService,
) {

    @McpTool(
        name = "get_defect_summary",
        description = "작업일의 범위에서 기준(LINE 라인, EQUIPMENT 설비, ITEM 품목, DEFECT_TYPE 불량 유형)별 불량률을 본다. " +
            "작업일은 06시부터 다음 날 06시까지다. 묶음마다 만든 수량, 불량, 불량률, 금형의 예상 수율로 낸 예상 불량 수와 예상 불량률, " +
            "차이(불량률 - 예상 불량률, 양수면 평소보다 나쁨), 그 가운데 금형을 바꾼 직후 버린 초기허용불량의 수를 준다. " +
            "비율은 0.0917 처럼 소수다. 불량 유형으로 묶으면 분모는 거른 범위 전체의 만든 수량이고 예상은 비어 있다. " +
            "가장 나쁜 것부터 놓고, 거른 범위 전체의 합계를 함께 준다. 기간은 31 작업일까지다.",
        annotations = McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = false),
    )
    fun getDefectSummary(
        @McpToolParam(description = "시작 작업일(포함). 예: 2026-12-01", required = true) fromDate: String,
        @McpToolParam(description = "끝 작업일(포함). 예: 2026-12-03", required = true) toDate: String,
        @McpToolParam(description = "묶는 기준. LINE, EQUIPMENT, ITEM, DEFECT_TYPE 가운데 하나", required = true) groupBy: String,
        @McpToolParam(description = "이 설비의 것만 본다. 예: eq05", required = false) equipmentCode: String?,
        @McpToolParam(description = "이 품목의 것만 본다. 예: S-WA1-RH", required = false) itemCode: String?,
    ): DefectSummaryToolResponse = toolCall {
        // 틀린 입력을 모두 모아 한 번에 알린다. 하나를 고쳐 다시 불러야 다음 것을 알게 되지 않게 한다
        val errors = mutableListOf<String>()
        val from = collect(errors) { parseDate("fromDate", fromDate) }
        val to = collect(errors) { parseDate("toDate", toDate) }
        val group = collect(errors) { parseGroupBy(groupBy) }
        if (from != null && to != null) errors += rangeErrors(from, to)
        if (errors.isNotEmpty() || from == null || to == null || group == null) throw BusinessException(INVALID_REQUEST, errors)

        val equipmentId = equipmentCode?.let { equipmentService.findIdByCode(it) ?: throw BusinessException(EQUIPMENT_NOT_FOUND, listOf(it)) }
        val itemId = itemCode?.let { itemService.findByItemCodes(listOf(it))[it]?.itemId ?: throw BusinessException(ITEM_NOT_FOUND, listOf(it)) }

        DefectSummaryToolResponse.of(from, to, group, defectRecordService.summarize(from, to, group, equipmentId, itemId))
    }

    private fun <T> collect(
        errors: MutableList<String>,
        read: () -> T,
    ): T? = try {
        read()
    } catch (e: BusinessException) {
        errors += e.details
        null
    }

    // 한 번에 한 달까지만 모은다. 더 긴 기간은 나눠 부르게 한다
    private fun rangeErrors(
        from: LocalDate,
        to: LocalDate,
    ): List<String> = when {
        to.isBefore(from) -> listOf("toDate 는 fromDate 보다 앞설 수 없습니다: $from ~ $to")
        ChronoUnit.DAYS.between(from, to) + 1 > MAX_WORK_DAYS -> listOf("기간은 ${MAX_WORK_DAYS} 작업일을 넘을 수 없습니다: $from ~ $to")
        else -> emptyList()
    }

    private fun parseGroupBy(value: String): DefectGroupBy =
        DefectGroupBy.entries.firstOrNull { it.name == value }
            ?: throw BusinessException(INVALID_REQUEST, listOf("groupBy 는 ${DefectGroupBy.entries.joinToString(", ")} 가운데 하나여야 합니다: $value"))

    companion object {
        private const val MAX_WORK_DAYS = 31
    }
}
