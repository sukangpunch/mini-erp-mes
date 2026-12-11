package com.minierp.core.mcp.salesorder.tool

import com.minierp.core.erp.salesorder.dto.request.RegisterSalesOrderLineRequest
import com.minierp.core.erp.salesorder.dto.request.RegisterSalesOrderRequest
import com.minierp.core.erp.salesorder.facade.SalesOrderFacade
import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import io.modelcontextprotocol.client.McpClient
import io.modelcontextprotocol.client.McpSyncClient
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport
import io.modelcontextprotocol.spec.McpSchema
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 에이전트가 쓰는 길 그대로, MCP 클라이언트로 실제 포트의 /mcp 에 붙어 수주 도구를 부른다.
 * 도구 목록에 무엇이 어떤 설명으로 보이는지와, 부른 결과가 무엇인지를 본다.
 * 수주는 등록의 입구로 넣고 실제로 커밋하므로 끝난 뒤 지운다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SalesOrderToolsTest {

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var salesOrderFacade: SalesOrderFacade

    @Autowired
    lateinit var jsonMapper: JsonMapper

    @LocalServerPort
    var port: Int = 0

    private val clients = mutableListOf<McpSyncClient>()

    @AfterEach
    fun `붙은 것을 끊고 넣은 것을 지운다`() {
        clients.forEach { it.closeGracefully() }
        masterFixture.수주와_기준정보를_지운다()
    }

    @Nested
    @DisplayName("tools/list - 에이전트에게 도구 목록을 알린다")
    inner class ListTools {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `목록을 받으면 수주 도구가 설명, 꼭 받아야 하는 수주번호, 읽기만 한다는 표시와 함께 보인다`() {
                // given: 따로 준비할 것이 없다. 목록은 데이터와 관계없다

                // when
                val tools = client().listTools().tools()

                // then: 에이전트는 이름과 설명만 보고 도구를 고르므로 설명이 비어 있으면 안 된다
                val tool = tools.single { it.name() == "get_sales_order" }
                assertThat(tool.description()).contains("수주번호")
                val schema = tool.inputSchema()
                assertThat((schema["properties"] as Map<*, *>).keys).containsExactly("orderNo")
                assertThat(schema["required"] as List<*>).containsExactly("orderNo")
                // 표시를 빼면 MCP 의 기본값은 "지우거나 바꿀 수 있는 도구"다. 조회 도구가 그렇게 보이면 안 된다
                val hints = tool.annotations()
                assertThat(hints.readOnlyHint()).isTrue()
                assertThat(hints.destructiveHint()).isFalse()
                assertThat(hints.idempotentHint()).isTrue()
                assertThat(hints.openWorldHint()).isFalse()
            }
        }
    }

    @Nested
    @DisplayName("get_sales_order - 수주번호로 수주 한 건을 본다")
    inner class GetSalesOrder {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `있는 수주번호로 부르면 고객과 주문 시각, 줄마다의 품목과 수량과 납기와 상태를 돌려준다`() {
                // given: B사가 휠아치 몰딩 50개를 12-05 납기로 주문했다
                val orderNo = 수주를_넣는다()

                // when
                val result = call(orderNo)

                // then
                assertThat(result.isError()).isNotEqualTo(true)
                val body = bodyOf(result)
                assertThat(body["orderNo"].asString()).isEqualTo(orderNo)
                assertThat(body["customerName"].asString()).isEqualTo("B사")
                assertThat(body["customerPoNo"].asString()).isEqualTo("B-1")
                assertThat(body["orderedAt"].asString()).isEqualTo("2026-11-23T08:00:00")
                assertThat(body["lines"]).hasSize(1)
                val line = body["lines"][0]
                assertThat(line["lineNo"].asLong()).isEqualTo(1)
                assertThat(line["itemCode"].asString()).isEqualTo("F-WA1-RH")
                assertThat(line["itemName"].asString()).isEqualTo("휠아치 몰딩 V1 RH")
                assertThat(line["orderQty"].asLong()).isEqualTo(50)
                assertThat(line["dueDate"].asString()).isEqualTo("2026-12-05")
                assertThat(line["status"].asString()).isEqualTo("OPEN")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 수주번호로 부르면 오류 결과에 오류 코드와 그 수주번호를 담는다`() {
                // given: 따로 준비할 것이 없다. 아무 수주도 없다

                // when
                val result = call("SO-NOPE")

                // then: 에이전트가 무엇이 틀렸는지 읽고 사람에게 다시 물을 수 있어야 한다
                assertThat(result.isError()).isTrue()
                // 둘째 줄부터는 Spring AI 가 원인의 메시지를 덧붙인 것이다
                assertThat(textOf(result).lines().first()).isEqualTo("SALES_ORDER_NOT_FOUND: 수주를 찾을 수 없습니다 (SO-NOPE)")
            }
        }
    }

    private fun 수주를_넣는다(): String {
        val customerId = masterFixture.고객("B사")
        masterFixture.완제품("F-WA1-RH", "휠아치 몰딩 V1 RH")
        return salesOrderFacade.register(
            RegisterSalesOrderRequest(
                customerId = customerId,
                customerPoNo = "B-1",
                orderedAt = LocalDateTime.of(2026, 11, 23, 8, 0),
                lines = listOf(RegisterSalesOrderLineRequest("F-WA1-RH", 50, LocalDate.of(2026, 12, 5))),
            ),
        ).orderNo
    }

    private fun client(): McpSyncClient {
        val transport = HttpClientStreamableHttpTransport.builder("http://localhost:$port").endpoint("/mcp").build()
        val client = McpClient.sync(transport).requestTimeout(Duration.ofSeconds(10)).build()
        clients += client
        client.initialize()
        return client
    }

    private fun call(orderNo: String): McpSchema.CallToolResult =
        client().callTool(McpSchema.CallToolRequest.builder("get_sales_order").arguments(mapOf("orderNo" to orderNo)).build())

    private fun textOf(result: McpSchema.CallToolResult): String =
        result.content().filterIsInstance<McpSchema.TextContent>().joinToString("\n") { it.text() }

    private fun bodyOf(result: McpSchema.CallToolResult): JsonNode = jsonMapper.readTree(textOf(result))
}
