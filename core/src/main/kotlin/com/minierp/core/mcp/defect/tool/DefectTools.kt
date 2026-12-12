package com.minierp.core.mcp.defect.tool

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.exception.CommonErrorCode.INVALID_REQUEST
import com.minierp.core.master.exception.MasterErrorCode.EQUIPMENT_NOT_FOUND
import com.minierp.core.master.exception.MasterErrorCode.ITEM_NOT_FOUND
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.master.service.ItemService
import com.minierp.core.mcp.defect.dto.response.DefectSummaryToolResponse
import com.minierp.core.mcp.defect.dto.response.DefectTimelineToolResponse
import com.minierp.core.mcp.support.parseDate
import com.minierp.core.mcp.support.toolCall
import com.minierp.core.mes.quality.domain.DefectBucket
import com.minierp.core.mes.quality.domain.DefectGroupBy
import com.minierp.core.mes.quality.service.DefectRecordService
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.WORK_ORDER_NOT_FOUND
import com.minierp.core.mes.workorder.service.WorkOrderService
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
    private val workOrderService: WorkOrderService,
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
        if (from != null && to != null) errors += rangeErrors(from, to, MAX_WORK_DAYS, "")
        if (errors.isNotEmpty() || from == null || to == null || group == null) throw BusinessException(INVALID_REQUEST, errors)

        val equipmentId = equipmentCode?.let { equipmentService.findIdByCode(it) ?: throw BusinessException(EQUIPMENT_NOT_FOUND, listOf(it)) }
        val itemId = itemCode?.let { itemService.findByItemCodes(listOf(it))[it]?.itemId ?: throw BusinessException(ITEM_NOT_FOUND, listOf(it)) }

        DefectSummaryToolResponse.of(from, to, group, defectRecordService.summarize(from, to, group, equipmentId, itemId))
    }

    @McpTool(
        name = "get_defect_timeline",
        description = "설비나 작업지시 하나의 불량이 언제 몰렸는지를 시간 칸마다 본다. 칸은 HOUR(1시간) 또는 SHIFT(교대, 주간 06~18시와 야간 18~06시)이고 " +
            "불량은 검사에서 찾은 시각의 칸에 센다. 칸마다 불량 수, 그 가운데 초기허용불량의 수, 유형별 수(많은 순서)를 주고 불량이 없는 칸도 0 으로 준다. " +
            "설비로 보면 작업일의 범위(06시부터 다음 날 06시까지가 하루)를 받고, 작업일이 끝난 뒤 늦게 찾은 불량은 다음 작업일의 칸에 든다. " +
            "작업지시로 보면 그 작업일이 기간이고 늦게 찾은 불량의 칸까지 늘어난다. 칸마다 불량률은 없으니 비율은 get_defect_summary 로 본다. " +
            "기간과 칸은 HOUR 면 7 작업일(168칸), SHIFT 면 31 작업일(62칸)까지이고, 작업지시의 불량을 그보다 늦게 찾았으면 칸에 넣지 않고 " +
            "total 에 더하며 그 수를 total.beyondBucketsDefectQty 로 준다.",
        annotations = McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = false),
    )
    fun getDefectTimeline(
        @McpToolParam(description = "칸의 크기. HOUR 또는 SHIFT", required = true) bucket: String,
        @McpToolParam(description = "이 설비의 불량을 본다. workOrderNo 와 둘 중 하나만 준다. 예: eq05", required = false) equipmentCode: String?,
        @McpToolParam(
            description = "이 작업지시의 불량을 본다. equipmentCode 와 둘 중 하나만 주고 기간은 주지 않는다. 예: WO-20261124-17",
            required = false,
        ) workOrderNo: String?,
        @McpToolParam(description = "설비로 볼 때 시작 작업일(포함). 예: 2026-11-24", required = false) fromDate: String?,
        @McpToolParam(description = "설비로 볼 때 끝 작업일(포함). 예: 2026-11-24", required = false) toDate: String?,
    ): DefectTimelineToolResponse = toolCall {
        val errors = mutableListOf<String>()
        val size = collect(errors) { parseBucket(bucket) }
        val from = fromDate?.let { collect(errors) { parseDate("fromDate", it) } }
        val to = toDate?.let { collect(errors) { parseDate("toDate", it) } }
        errors += targetErrors(equipmentCode, workOrderNo, fromDate, toDate)
        // 칸의 크기가 틀려도 거꾸로 된 기간은 함께 알린다. 상한만 칸의 크기를 안다
        if (equipmentCode != null && from != null && to != null) errors += rangeErrors(from, to, size?.maxWorkDays, "$size 칸의 ")
        if (errors.isNotEmpty() || size == null) throw BusinessException(INVALID_REQUEST, errors)

        when {
            workOrderNo != null -> timelineOfWorkOrder(workOrderNo, size)
            equipmentCode != null && from != null && to != null -> timelineOfEquipment(equipmentCode, from, to, size)
            // targetErrors 가 이미 막았으므로 오지 않는다
            else -> throw BusinessException(INVALID_REQUEST, targetErrors(equipmentCode, workOrderNo, fromDate, toDate))
        }
    }

    private fun parseBucket(value: String): DefectBucket =
        DefectBucket.entries.firstOrNull { it.name == value }
            ?: throw BusinessException(INVALID_REQUEST, listOf("bucket 은 ${DefectBucket.entries.joinToString(", ")} 가운데 하나여야 합니다: $value"))

    // 대상은 설비와 작업지시 가운데 하나다(DTL-01). 작업지시의 기간은 그 작업일이라 받지 않는다(DTL-03)
    private fun targetErrors(
        equipmentCode: String?,
        workOrderNo: String?,
        fromDate: String?,
        toDate: String?,
    ): List<String> {
        val targets = "${valueOf("equipmentCode", equipmentCode)}, ${valueOf("workOrderNo", workOrderNo)}"
        val dates = "${valueOf("fromDate", fromDate)}, ${valueOf("toDate", toDate)}"

        return when {
            (equipmentCode == null) == (workOrderNo == null) -> listOf("equipmentCode 와 workOrderNo 가운데 하나만 주어야 합니다: $targets")
            equipmentCode != null && (fromDate == null || toDate == null) -> listOf("설비로 볼 때는 fromDate 와 toDate 가 필요합니다: $dates")
            workOrderNo != null && (fromDate != null || toDate != null) -> listOf("작업지시로 볼 때는 fromDate 와 toDate 를 주지 않습니다: $dates")
            else -> emptyList()
        }
    }

    // 오류 글에 받은 값을 담는다. 빠진 값은 없음으로 적는다
    private fun valueOf(
        name: String,
        value: String?,
    ): String = "$name=${value ?: ABSENT}"

    private fun timelineOfWorkOrder(
        workOrderNo: String,
        bucket: DefectBucket,
    ): DefectTimelineToolResponse {
        val key = workOrderService.findKeyByNo(workOrderNo) ?: throw BusinessException(WORK_ORDER_NOT_FOUND, listOf(workOrderNo))
        val timeline = defectRecordService.timelineOfWorkOrder(key.workOrderId, key.workDate, bucket)

        return DefectTimelineToolResponse.of(null, workOrderNo, key.workDate, key.workDate, bucket, timeline)
    }

    private fun timelineOfEquipment(
        equipmentCode: String,
        from: LocalDate,
        to: LocalDate,
        bucket: DefectBucket,
    ): DefectTimelineToolResponse {
        val equipmentId = equipmentService.findIdByCode(equipmentCode) ?: throw BusinessException(EQUIPMENT_NOT_FOUND, listOf(equipmentCode))
        val timeline = defectRecordService.timelineOfEquipment(equipmentId, from, to, bucket)

        return DefectTimelineToolResponse.of(equipmentCode, null, from, to, bucket, timeline)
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

    // 한 번에 모으는 작업일의 수를 묶는다. 더 긴 기간은 나눠 부르게 한다. label 은 어느 칸의 상한인지를 앞에 붙이고, 상한을 모르면 순서만 본다
    private fun rangeErrors(
        from: LocalDate,
        to: LocalDate,
        maxWorkDays: Int?,
        label: String,
    ): List<String> = when {
        to.isBefore(from) -> listOf("toDate 는 fromDate 보다 앞설 수 없습니다: $from ~ $to")
        maxWorkDays != null && ChronoUnit.DAYS.between(from, to) + 1 > maxWorkDays ->
            listOf("${label}기간은 $maxWorkDays 작업일을 넘을 수 없습니다: $from ~ $to")
        else -> emptyList()
    }

    private fun parseGroupBy(value: String): DefectGroupBy =
        DefectGroupBy.entries.firstOrNull { it.name == value }
            ?: throw BusinessException(INVALID_REQUEST, listOf("groupBy 는 ${DefectGroupBy.entries.joinToString(", ")} 가운데 하나여야 합니다: $value"))

    companion object {
        private const val MAX_WORK_DAYS = 31
        private const val ABSENT = "없음"
    }
}
