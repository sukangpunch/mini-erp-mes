package com.minierp.core.mcp.salesorder.tool

import com.minierp.core.erp.salesorder.service.SalesOrderService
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
}
