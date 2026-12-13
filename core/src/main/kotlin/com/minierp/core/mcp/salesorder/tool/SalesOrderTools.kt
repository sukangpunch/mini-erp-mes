package com.minierp.core.mcp.salesorder.tool

import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.mcp.salesorder.dto.response.DeliveryRiskToolResponse
import com.minierp.core.mcp.salesorder.dto.response.SalesOrderToolResponse
import com.minierp.core.mcp.support.toolCall
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

/**
 * 수주를 보는 MCP 도구. 일은 ERP 의 공개 창구(서비스)가 하고, 여기서는 에이전트에게 줄 모양으로만 바꾼다.
 * 이름과 설명은 ontology/contracts.md 의 도구 목록을 따른다. 에이전트는 이 설명만 보고 도구를 고른다.
 */
@Component
class SalesOrderTools(
    private val salesOrderService: SalesOrderService,
) {

    @McpTool(
        name = "get_sales_order",
        description = "수주번호로 수주 한 건을 본다. 고객, 고객의 발주번호, 주문 시각과 줄마다의 품목, 주문 수량, 납기, " +
            "상태(OPEN 계획 전, PLANNED 계획됨, SHIPPED 출하됨, CANCELLED 취소)를 돌려준다.",
        // 표시를 빼면 MCP 의 기본값은 바꾸는 도구다. 우리 DB 만 읽고 몇 번 불러도 같다
        annotations = McpTool.McpAnnotations(
            readOnlyHint = true,
            destructiveHint = false,
            idempotentHint = true,
            openWorldHint = false,
        ),
    )
    fun getSalesOrder(
        @McpToolParam(description = "수주번호. 예: SO-20261203-000021", required = true) orderNo: String,
    ): SalesOrderToolResponse = toolCall {
        SalesOrderToolResponse.from(salesOrderService.getDetail(orderNo))
    }

    @McpTool(
        name = "get_delivery_risk",
        description = "납기가 가까운 수주 줄 중 위험한 것을 본다. 위험은 예약된 양품이 필요 수량에 모자란 것이고, " +
            "남은 작업지시의 예정 수량은 확보로 세지 않는다. 기간은 오늘부터 며칠로 받으며 안 주면 7일, 가장 길게 31일이고 " +
            "이미 지난 납기는 항상 포함한다. 위험한 줄만 돌려주고 기간 안 전체 줄 수와 위험한 줄 수를 함께 준다. " +
            "줄마다 수주번호, 줄 번호, 품목, 납기, 필요 수량, 예약된 양품, 부족한 수량, 남은 작업지시의 개수와 예정 수량을 준다. " +
            "규칙은 docs/domain/scenarios/delivery-risk.md 다.",
        annotations = McpTool.McpAnnotations(
            readOnlyHint = true,
            destructiveHint = false,
            idempotentHint = true,
            openWorldHint = false,
        ),
    )
    fun getDeliveryRisk(
        @McpToolParam(description = "오늘부터 며칠 안의 납기를 볼지. 안 주면 7일, 1부터 31까지. 예: 7", required = false) withinDays: Int?,
    ): DeliveryRiskToolResponse = toolCall {
        DeliveryRiskToolResponse.from(salesOrderService.getDeliveryRisk(withinDays ?: DEFAULT_WITHIN_DAYS))
    }

    companion object {
        private const val DEFAULT_WITHIN_DAYS = 7
    }
}
