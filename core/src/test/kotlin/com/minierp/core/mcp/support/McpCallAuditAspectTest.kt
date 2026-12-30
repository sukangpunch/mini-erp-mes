package com.minierp.core.mcp.support

import com.minierp.core.auth.infrastructure.AccessTokenIssuer
import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.McpTestClient
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.mcp.calllog.domain.McpCallLog
import com.minierp.core.mcp.calllog.mapper.McpCallLogMapper
import com.minierp.core.mcp.fixture.McpCallerFixture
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

/**
 * 에이전트처럼 실제 포트의 /mcp 로 도구를 불러, 부를 때마다 호출 기록이 한 줄씩 남는지 본다(#189).
 * 서버는 다른 트랜잭션에서 기록하므로 롤백으로 치울 수 없다. 부른 사람과 기록은 클라이언트를 끊을 때 지운다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class McpCallAuditAspectTest {

    @Autowired
    lateinit var mcpCallLogMapper: McpCallLogMapper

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
    fun `붙은 것을 끊고 부른 사람과 기록을 지운다`() {
        client.close()
    }

    @Nested
    @DisplayName("record - 도구를 부를 때마다 호출 기록을 남긴다")
    inner class Record {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `도구가 답하면 부른 사람과 게임 시각과 넘긴 값과 OK 를 남긴다`() {
                // given: 설비가 하나도 없어도 목록 도구는 답한다

                // when
                val result = client.call("list_equipment")

                // then
                assertThat(result.isError()).isNotEqualTo(true)
                val log = myLogs().single()
                assertThat(log.toolName).isEqualTo("list_equipment")
                assertThat(log.userId).isEqualTo(client.userId)
                assertThat(log.calledAt).isEqualTo(FixedClockConfiguration.NOW)
                assertThat(jsonMapper.readTree(log.argumentsJson).isEmpty).isTrue()
                assertThat(log.resultCode).isEqualTo("OK")
            }

            @Test
            fun `도구가 업무 오류로 실패해도 넘긴 값과 그 오류 코드를 남긴다`() {
                // given: 없는 품목이다

                // when
                val result = client.call("get_stock", mapOf("itemCode" to "NOPE"))

                // then
                assertThat(result.isError()).isTrue()
                val log = myLogs().single()
                assertThat(log.toolName).isEqualTo("get_stock")
                assertThat(jsonMapper.readTree(log.argumentsJson)["itemCode"].asString()).isEqualTo("NOPE")
                assertThat(log.resultCode).isEqualTo("ITEM_NOT_FOUND")
            }

            @Test
            fun `빠진 값은 넘긴 값에 적지 않고 부른 만큼 줄이 쌓인다`() {
                // given: 설비 코드를 빼고 작업지시를 두 번 본다

                // when
                client.call("list_work_orders", mapOf("workDate" to "2026-11-24"))
                client.call("list_work_orders", mapOf("workDate" to "2026-11-25"))

                // then
                val logs = myLogs()
                assertThat(logs).hasSize(2)
                assertThat(logs.map { jsonMapper.readTree(it.argumentsJson).propertyNames().toList() })
                    .containsOnly(listOf("workDate"))
            }

            @Test
            fun `도구 함수에 닿지 못한 없는 도구의 호출은 남지 않는다`() {
                // given: 기록은 도구 함수를 감싸서 남기므로 MCP 입구에서 막힌 호출은 빠진다(2026-12-21에 사용자가 정함)

                // when
                runCatching { client.call("no_such_tool") }

                // then
                assertThat(myLogs()).isEmpty()
            }
        }
    }

    private fun myLogs(): List<McpCallLog> =
        mcpCallLogMapper.findMcpCallLogs(FixedClockConfiguration.NOW, FixedClockConfiguration.NOW.plusSeconds(1), null, 0, 100)
            .filter { it.userId == client.userId }
}
