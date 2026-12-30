package com.minierp.core.mcp.stock.tool

import com.minierp.core.auth.infrastructure.AccessTokenIssuer
import com.minierp.core.erp.stock.domain.MovementType
import com.minierp.core.erp.stock.domain.StockMovement
import com.minierp.core.erp.stock.fixture.StockFixture
import com.minierp.core.erp.stock.mapper.StockMapper
import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.McpTestClient
import com.minierp.core.mcp.fixture.McpCallerFixture
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.master.service.ItemService
import com.minierp.core.mes.production.fixture.WorkOrderSeed
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import tools.jackson.databind.json.JsonMapper
import java.math.BigDecimal
import java.time.LocalDateTime

/**
 * MCP 클라이언트로 실제 포트의 /mcp 에 붙어 재고 도구를 부른다.
 * 서버는 다른 트랜잭션에서 읽으므로 준비 데이터를 실제로 커밋하고 끝난 뒤 지운다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class StockToolsTest {

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var stockFixture: StockFixture

    @Autowired
    lateinit var workOrderSeed: WorkOrderSeed

    @Autowired
    lateinit var stockMapper: StockMapper

    @Autowired
    lateinit var itemService: ItemService

    @Autowired
    lateinit var jsonMapper: JsonMapper

    @Autowired
    lateinit var accessTokenIssuer: AccessTokenIssuer

    @Autowired
    lateinit var mcpCallerFixture: McpCallerFixture

    @LocalServerPort
    var port: Int = 0

    private lateinit var client: McpTestClient

    @BeforeEach
    fun `클라이언트를 붙인다`() {
        client = McpTestClient(port, jsonMapper, accessTokenIssuer, mcpCallerFixture)
    }

    @AfterEach
    fun `붙은 것을 끊고 넣은 것을 지운다`() {
        client.close()
        masterFixture.계획과_기준정보를_지운다()
    }

    @Nested
    @DisplayName("get_stock - 품목 하나의 재고와 최근 이동을 본다")
    inner class GetStock {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `창고에 있는 수, 예약된 수, 쓸 수 있는 수와 최근 이동을 작업지시 번호와 함께 돌려준다`() {
                // given: 성형품 S-LH 가 120 개 있고 50 개가 잡혀 있다. 작업지시 하나가 30 개를 넣었다
                val workOrder = workOrderSeed.작업지시들(masterFixture.사출기("eq03"), cavityCount = 2, plannedQtys = listOf(104)).single()
                val semiId = itemService.findByItemCodes(listOf("S-LH")).getValue("S-LH").itemId
                stockFixture.재고(semiId, onHandQty = 120, reservedQty = 50)
                stockMapper.insertStockMovement(
                    StockMovement(
                        stockMapper.findNextStockMovementId(), semiId, null, MovementType.PRODUCTION, BigDecimal(30),
                        LocalDateTime.of(2026, 11, 24, 12, 0), null, null, workOrder.workOrderId, null,
                    ),
                )

                // when
                val result = client.call("get_stock", mapOf("itemCode" to "S-LH"))

                // then
                assertThat(result.isError()).isNotEqualTo(true)
                val body = client.bodyOf(result)
                assertThat(body["itemCode"].asString()).isEqualTo("S-LH")
                assertThat(body["itemType"].asString()).isEqualTo("SEMI")
                assertThat(body["unit"].asString()).isEqualTo("EA")
                assertThat(body["onHandQty"].decimalValue()).isEqualByComparingTo("120")
                assertThat(body["reservedQty"].decimalValue()).isEqualByComparingTo("50")
                assertThat(body["availableQty"].decimalValue()).isEqualByComparingTo("70")
                val movement = body["recentMovements"].single()
                assertThat(movement["movementType"].asString()).isEqualTo("PRODUCTION")
                assertThat(movement["qty"].decimalValue()).isEqualByComparingTo("30")
                assertThat(movement["workOrderNo"].asString()).isEqualTo("WO-20261124-${workOrder.workOrderId}")
            }

            @Test
            fun `목록에서 재고 도구는 읽기만 한다고 보이고 품목 코드를 꼭 받는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val tool = client.tool("get_stock")

                // then
                assertThat(tool.annotations().readOnlyHint()).isTrue()
                assertThat(tool.inputSchema()["required"] as List<*>).containsExactly("itemCode")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 품목으로 부르면 오류 결과에 ITEM_NOT_FOUND 와 그 품목 코드를 담는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = client.call("get_stock", mapOf("itemCode" to "X-NOPE"))

                // then
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result)).isEqualTo("ITEM_NOT_FOUND: 품목을 찾을 수 없습니다 (X-NOPE)")
            }
        }
    }
}
