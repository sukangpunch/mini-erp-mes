package com.minierp.core.mcp.production.tool

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.exception.CommonErrorCode.INVALID_REQUEST
import com.minierp.core.master.exception.MasterErrorCode.EQUIPMENT_NOT_FOUND
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.mcp.production.dto.response.ProcessTrendToolResponse
import com.minierp.core.mcp.support.collectErrors
import com.minierp.core.mcp.support.parseBucket
import com.minierp.core.mcp.support.parseDate
import com.minierp.core.mcp.support.rangeErrors
import com.minierp.core.mcp.support.targetErrors
import com.minierp.core.mcp.support.toolCall
import com.minierp.core.mes.production.domain.ProcessValue
import com.minierp.core.mes.production.service.CycleLogService
import com.minierp.core.mes.quality.domain.DefectBucket
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.WORK_ORDER_NOT_FOUND
import com.minierp.core.mes.workorder.service.WorkOrderService
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component
import java.time.LocalDate

/**
 * 생산(사이클 로그)을 보는 MCP 도구. 사이클 로그는 MES 의 생산 업무가 DB 에서 칸마다 줄이고, 여기서는 입력을 읽고 에이전트에게 줄 모양으로만 바꾼다.
 * 이름과 설명은 ontology/contracts.md 의 도구 목록을 따른다.
 */
@Component
class ProductionTools(
    private val cycleLogService: CycleLogService,
    private val equipmentService: EquipmentService,
    private val workOrderService: WorkOrderService,
) {

    @McpTool(
        name = "get_process_trend",
        description = "설비나 작업지시 하나의 공정값이 시간 칸마다 어떻게 움직였는지 본다. 칸은 get_defect_timeline 과 같은 HOUR(1시간) 또는 " +
            "SHIFT(교대, 주간 06~18시와 야간 18~06시)라 불량이 몰린 칸과 나란히 놓을 수 있다. 칸마다 사이클 수와 공정값마다 평균(소수 둘째 자리), " +
            "최소, 최대를 주고 사이클이 없는 칸도 사이클 0 과 빈 값으로 준다. 기간 전체(total)의 평균은 모든 사이클의 평균이라 평소의 기준으로 쓴다. " +
            "공정값은 cycleTimeSec, barrelTemp, moldTemp, hopperTemp, injectionPressure, injectionSpeed, fillingTimeSec, cushion 이고 " +
            "values 로 고르며 고르지 않으면 모두 준다. 조립 설비는 cycleTimeSec 만 있다. 설비로 보면 작업일의 범위(06시부터 다음 날 06시까지가 하루)를 받고, " +
            "작업지시로 보면 그 작업일이 기간이며 그 작업지시의 사이클만 센다. 기간은 HOUR 면 7 작업일, SHIFT 면 31 작업일까지다.",
        annotations = McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = false),
    )
    fun getProcessTrend(
        @McpToolParam(description = "칸의 크기. HOUR 또는 SHIFT", required = true) bucket: String,
        @McpToolParam(description = "이 설비의 사이클을 본다. workOrderNo 와 둘 중 하나만 준다. 예: eq05", required = false) equipmentCode: String?,
        @McpToolParam(
            description = "이 작업지시의 사이클을 본다. equipmentCode 와 둘 중 하나만 주고 기간은 주지 않는다. 예: WO-20261124-17",
            required = false,
        ) workOrderNo: String?,
        @McpToolParam(description = "설비로 볼 때 시작 작업일(포함). 예: 2026-12-01", required = false) fromDate: String?,
        @McpToolParam(description = "설비로 볼 때 끝 작업일(포함). 예: 2026-12-01", required = false) toDate: String?,
        @McpToolParam(description = "볼 공정값의 이름들. 빼면 여덟 모두. 예: [\"moldTemp\", \"injectionPressure\"]", required = false) values: List<String>?,
    ): ProcessTrendToolResponse = toolCall {
        // 틀린 입력을 모두 모아 한 번에 알린다
        val errors = mutableListOf<String>()
        val size = collectErrors(errors) { parseBucket(bucket) }
        val chosen = collectErrors(errors) { parseValues(values.orEmpty()) }
        val from = fromDate?.let { collectErrors(errors) { parseDate("fromDate", it) } }
        val to = toDate?.let { collectErrors(errors) { parseDate("toDate", it) } }
        errors += targetErrors(equipmentCode, workOrderNo, fromDate, toDate)
        // 칸의 크기가 틀려도 거꾸로 된 기간은 함께 알린다. 상한만 칸의 크기를 안다(PTR-08)
        if (equipmentCode != null && from != null && to != null) errors += rangeErrors(from, to, size?.maxWorkDays, "$size 칸의 ")
        if (errors.isNotEmpty() || size == null || chosen == null) throw BusinessException(INVALID_REQUEST, errors)

        when {
            workOrderNo != null -> trendOfWorkOrder(workOrderNo, size, chosen)
            equipmentCode != null && from != null && to != null -> trendOfEquipment(equipmentCode, from, to, size, chosen)
            // targetErrors 가 이미 막았으므로 오지 않는다
            else -> throw BusinessException(INVALID_REQUEST, targetErrors(equipmentCode, workOrderNo, fromDate, toDate))
        }
    }

    // 모르는 이름은 모두 모아 알린다(PTR-04)
    private fun parseValues(keys: List<String>): List<ProcessValue> {
        val unknown = keys.filter { ProcessValue.ofKey(it) == null }
        if (unknown.isNotEmpty()) {
            val known = ProcessValue.entries.joinToString(", ") { it.key }
            throw BusinessException(INVALID_REQUEST, listOf("values 는 $known 가운데에서 골라야 합니다: ${unknown.joinToString(", ")}"))
        }
        return keys.mapNotNull { ProcessValue.ofKey(it) }
    }

    private fun trendOfWorkOrder(
        workOrderNo: String,
        bucket: DefectBucket,
        values: List<ProcessValue>,
    ): ProcessTrendToolResponse {
        val key = workOrderService.findKeyByNo(workOrderNo) ?: throw BusinessException(WORK_ORDER_NOT_FOUND, listOf(workOrderNo))
        val trend = cycleLogService.trendOfWorkOrder(key.workOrderId, key.workDate, bucket, values)

        return ProcessTrendToolResponse.of(null, workOrderNo, key.workDate, key.workDate, bucket, trend)
    }

    private fun trendOfEquipment(
        equipmentCode: String,
        from: LocalDate,
        to: LocalDate,
        bucket: DefectBucket,
        values: List<ProcessValue>,
    ): ProcessTrendToolResponse {
        val equipmentId = equipmentService.findIdByCode(equipmentCode) ?: throw BusinessException(EQUIPMENT_NOT_FOUND, listOf(equipmentCode))
        val trend = cycleLogService.trendOfEquipment(equipmentId, from, to, bucket, values)

        return ProcessTrendToolResponse.of(equipmentCode, null, from, to, bucket, trend)
    }
}
