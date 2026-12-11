package com.minierp.core.mcp.stock.tool

import com.minierp.core.erp.stock.service.StockService
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.exception.MasterErrorCode.ITEM_NOT_FOUND
import com.minierp.core.master.service.ItemService
import com.minierp.core.mcp.stock.dto.response.StockToolResponse
import com.minierp.core.mcp.support.toolCall
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

/**
 * 재고를 보는 MCP 도구. 일은 ERP 의 공개 창구와 기준정보가 하고, 여기서는 에이전트에게 줄 모양으로만 바꾼다.
 * 이름과 설명은 ontology/contracts.md 의 도구 목록을 따른다.
 */
@Component
class StockTools(
    private val stockService: StockService,
    private val itemService: ItemService,
) {

    @McpTool(
        name = "get_stock",
        description = "품목 하나의 재고를 본다. 창고에 있는 수, 수주 몫으로 잡힌 예약, 쓸 수 있는 수(창고에 있는 수 - 예약)와 " +
            "최근 재고 이동 20 건(종류, 수량, 게임 시각, 원인이 된 작업지시나 출하의 번호)을 돌려준다. 원자재는 kg 이라 소수가 있다.",
        annotations = McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = false),
    )
    fun getStock(
        @McpToolParam(description = "품목 코드. 완제품은 F-, 성형품은 S-, 원자재는 R- 로 시작한다. 예: F-WA1-RH", required = true) itemCode: String,
    ): StockToolResponse = toolCall {
        val item = itemService.findByItemCodes(listOf(itemCode))[itemCode] ?: throw BusinessException(ITEM_NOT_FOUND, listOf(itemCode))
        StockToolResponse.of(item, stockService.getItemStock(item.itemId))
    }
}
