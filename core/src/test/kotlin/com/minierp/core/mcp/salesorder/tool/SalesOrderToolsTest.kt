package com.minierp.core.mcp.salesorder.tool

import com.minierp.core.auth.infrastructure.AccessTokenIssuer
import com.minierp.core.erp.salesorder.dto.request.RegisterSalesOrderLineRequest
import com.minierp.core.erp.salesorder.dto.request.RegisterSalesOrderRequest
import com.minierp.core.erp.salesorder.facade.SalesOrderFacade
import com.minierp.core.erp.salesorder.fixture.DeliveryRiskSeed
import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.McpTestClient
import com.minierp.core.mcp.fixture.McpCallerFixture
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
import org.springframework.http.HttpHeaders.AUTHORIZATION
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
    lateinit var deliveryRiskSeed: DeliveryRiskSeed

    @Autowired
    lateinit var jsonMapper: JsonMapper

    @Autowired
    lateinit var accessTokenIssuer: AccessTokenIssuer

    @Autowired
    lateinit var mcpCallerFixture: McpCallerFixture

    @LocalServerPort
    var port: Int = 0

    private val clients = mutableListOf<McpSyncClient>()

    private val callerIds = mutableListOf<Long>()

    @AfterEach
    fun `붙은 것을 끊고 넣은 것을 지운다`() {
        clients.forEach { it.closeGracefully() }
        callerIds.forEach { mcpCallerFixture.부르는_사람과_호출_기록을_지운다(it) }
        masterFixture.계획과_기준정보를_지운다()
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

    @Nested
    @DisplayName("get_delivery_risk - 납기가 가까운 줄 중 위험한 것을 본다")
    inner class GetDeliveryRisk {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `며칠을 주지 않으면 기본 일곱 날로 보고 위험한 줄만 납기 순서로 준다`() {
                // given: 시나리오 공장. 고정 시계의 오늘은 2026-11-23이다
                masterFixture.계획과_기준정보를_지운다()
                deliveryRiskSeed.시나리오_공장()
                val client = McpTestClient(port, jsonMapper, accessTokenIssuer, mcpCallerFixture)

                // when
                val result = client.use { it.call("get_delivery_risk") }

                // then: DLR-01, DLR-02, DLR-03, DLR-05
                assertThat(result.isError()).isNotEqualTo(true)
                val body = bodyOf(result)
                assertThat(body["withinDays"].asInt()).isEqualTo(7)
                assertThat(body["baseDate"].asString()).isEqualTo("2026-11-23")
                assertThat(body["dueLimit"].asString()).isEqualTo("2026-11-29")
                assertThat(body["totalLineCount"].asLong()).isEqualTo(3)
                assertThat(body["riskyLineCount"].asLong()).isEqualTo(2)
                val lines = body["lines"]
                assertThat(lines.toList().map { it["orderNo"].asString() }).containsExactly("SO-DR-C", "SO-DR-A")
                assertThat(lines[0]["shortageQty"].asLong()).isEqualTo(20)
                val a = lines[1]
                assertThat(a["itemCode"].asString()).isEqualTo("F-DR")
                assertThat(a["dueDate"].asString()).isEqualTo("2026-11-25")
                assertThat(a["orderQty"].asLong()).isEqualTo(100)
                assertThat(a["reservedQty"].asLong()).isEqualTo(60)
                assertThat(a["shortageQty"].asLong()).isEqualTo(40)
                assertThat(a["remainingWorkOrderCount"].asLong()).isEqualTo(1)
                assertThat(a["remainingPlannedQty"].asLong()).isEqualTo(40)
            }

            @Test
            fun `서른한 날로 보면 먼 납기의 부족한 줄도 위험으로 준다`() {
                // given: 시나리오 공장
                masterFixture.계획과_기준정보를_지운다()
                deliveryRiskSeed.시나리오_공장()
                val client = McpTestClient(port, jsonMapper, accessTokenIssuer, mcpCallerFixture)

                // when
                val result = client.use { it.call("get_delivery_risk", mapOf("withinDays" to 31)) }

                // then: DLR-02
                assertThat(result.isError()).isNotEqualTo(true)
                val body = bodyOf(result)
                assertThat(body["totalLineCount"].asLong()).isEqualTo(4)
                assertThat(body["riskyLineCount"].asLong()).isEqualTo(3)
                assertThat(body["lines"].toList().map { it["orderNo"].asString() }).containsExactly("SO-DR-C", "SO-DR-A", "SO-DR-D")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `며칠이 0이나 32면 isError 와 받은 값을 담은 INVALID_REQUEST 다`() {
                // given: 따로 준비할 것이 없다
                val client = McpTestClient(port, jsonMapper, accessTokenIssuer, mcpCallerFixture)

                // when
                val zero = client.use { it.call("get_delivery_risk", mapOf("withinDays" to 0)) }
                val over = McpTestClient(port, jsonMapper, accessTokenIssuer, mcpCallerFixture).use { it.call("get_delivery_risk", mapOf("withinDays" to 32)) }

                // then: DLR-08
                assertThat(zero.isError()).isTrue()
                assertThat(textOf(zero).lines().first())
                    .isEqualTo("INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (withinDays 는 1부터 31 사이여야 합니다: 0)")
                assertThat(over.isError()).isTrue()
                assertThat(textOf(over).lines().first())
                    .isEqualTo("INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (withinDays 는 1부터 31 사이여야 합니다: 32)")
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
        // 에이전트처럼 에이전트용 JWT 를 싣는다(AUTH-08). 호출 기록이 사용자를 가리키므로 실제 사용자로 부른다(#189)
        val caller = mcpCallerFixture.부르는_사람을_넣는다()
        callerIds += caller.userId
        val token = accessTokenIssuer.issueForAgent(caller).accessToken
        val transport = HttpClientStreamableHttpTransport.builder("http://localhost:$port")
            .endpoint("/mcp")
            .httpRequestCustomizer { builder, _, _, _, _ -> builder.header(AUTHORIZATION, "Bearer $token") }
            .build()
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
