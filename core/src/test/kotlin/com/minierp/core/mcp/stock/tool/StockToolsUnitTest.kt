package com.minierp.core.mcp.stock.tool

import com.minierp.core.erp.stock.domain.MovementType
import com.minierp.core.erp.stock.dto.internal.ItemStockDto
import com.minierp.core.erp.stock.dto.internal.RecentMovementDto
import com.minierp.core.erp.stock.service.StockService
import com.minierp.core.master.domain.Item
import com.minierp.core.master.domain.ItemType
import com.minierp.core.master.domain.ItemUnit
import com.minierp.core.master.service.ItemService
import com.minierp.core.mcp.support.ToolCallException
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDateTime

/** 재고 도구가 ERP 의 결과를 에이전트에게 줄 모양으로 바꾸는지를 서비스 없이 확인한다. MCP 로 정말 불리는지는 StockToolsTest 가 본다. */
class StockToolsUnitTest {

    private val stockService = mockk<StockService>()
    private val itemService = mockk<ItemService>()
    private val stockTools = StockTools(stockService, itemService)

    @Nested
    @DisplayName("getStock - 품목 하나의 재고와 최근 이동을 본다")
    inner class GetStock {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `쓸 수 있는 수는 창고에 있는 수에서 예약된 수를 뺀 것이고 원자재는 소수를 그대로 둔다`() {
                // given: 수지 1250.5 kg 가운데 1000 kg 이 잡혀 있다
                every { itemService.findByItemCodes(listOf("R-PP")) } returns mapOf("R-PP" to Item(9, "R-PP", "PP 수지", ItemType.RAW, ItemUnit.KG))
                val movement = RecentMovementDto(MovementType.RECEIPT, BigDecimal("500.5"), LocalDateTime.of(2026, 11, 24, 9, 0), null, null)
                every { stockService.getItemStock(9) } returns ItemStockDto(BigDecimal("1250.5"), BigDecimal("1000"), listOf(movement))

                // when
                val response = stockTools.getStock("R-PP")

                // then
                assertThat(response.itemName).isEqualTo("PP 수지")
                assertThat(response.unit).isEqualTo(ItemUnit.KG)
                assertThat(response.availableQty).isEqualByComparingTo("250.5")
                assertThat(response.recentMovements.single().qty).isEqualByComparingTo("500.5")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 품목이면 ITEM_NOT_FOUND 에 품목 코드를 담고 재고를 읽지 않는다`() {
                // given
                every { itemService.findByItemCodes(listOf("X-NOPE")) } returns emptyMap()

                // when & then
                assertThatThrownBy { stockTools.getStock("X-NOPE") }
                    .isInstanceOf(ToolCallException::class.java)
                    .hasMessage("ITEM_NOT_FOUND: 품목을 찾을 수 없습니다 (X-NOPE)")
                verify(exactly = 0) { stockService.getItemStock(any()) }
            }
        }
    }
}
