package com.minierp.core.mcp.workorder.tool

import com.minierp.core.auth.support.AccessTokenIssuer
import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.McpTestClient
import com.minierp.core.mcp.fixture.McpCallerFixture
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.production.domain.ProductionResult
import com.minierp.core.mes.production.domain.ResultStatus
import com.minierp.core.mes.production.fixture.WorkOrderSeed
import com.minierp.core.mes.production.mapper.ProductionResultMapper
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
 * MCP 클라이언트로 실제 포트의 /mcp 에 붙어 작업지시 도구를 부른다.
 * 서버는 다른 트랜잭션에서 읽으므로 준비 데이터를 실제로 커밋하고 끝난 뒤 지운다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WorkOrderToolsTest {

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var workOrderSeed: WorkOrderSeed

    @Autowired
    lateinit var productionResultMapper: ProductionResultMapper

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
    @DisplayName("list_work_orders - 작업일 하나의 작업지시와 진척을 본다")
    inner class ListWorkOrders {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그 작업일의 작업지시를 설비와 시작의 순서로 실적과 함께 돌려준다`() {
                // given: 11-24 에 eq03 의 작업지시 둘. 앞의 것이 주간에 20 번(40 개)을 찍었고 그 가운데 3 개가 불량이다
                val (first, second) = workOrderSeed.사출_작업지시_둘()
                val (dayShift, _) = masterFixture.교대()
                productionResultMapper.mergeProductionResult(ProductionResult(first.workOrderId, dayShift, 20, 40, 3, 37, ResultStatus.OPEN, null))

                // when
                val result = client.call("list_work_orders", mapOf("workDate" to "2026-11-24", "equipmentCode" to "eq03"))

                // then
                assertThat(result.isError()).isNotEqualTo(true)
                val body = client.bodyOf(result)
                assertThat(body["workDate"].asString()).isEqualTo("2026-11-24")
                val workOrders = body["workOrders"]
                assertThat(workOrders.toList().map { it["workOrderNo"].asString() })
                    .containsExactly("WO-20261124-${first.workOrderId}", "WO-20261124-${second.workOrderId}")
                val done = workOrders[0]
                assertThat(done["equipmentCode"].asString()).isEqualTo("eq03")
                assertThat(done["moldCode"].asString()).isEqualTo("M-01")
                assertThat(done["itemCode"].asString()).isEqualTo("S-LH")
                assertThat(done["status"].asString()).isEqualTo("RELEASED")
                assertThat(done["plannedQty"].asLong()).isEqualTo(104)
                assertThat(done["cycleCount"].asLong()).isEqualTo(20)
                assertThat(done["producedQty"].asLong()).isEqualTo(40)
                assertThat(done["defectQty"].asLong()).isEqualTo(3)
                assertThat(done["goodQty"].asLong()).isEqualTo(37)
                assertThat(workOrders[1]["producedQty"].asLong()).isEqualTo(0)
            }

            @Test
            fun `목록에서 작업지시 도구는 읽기만 한다고 보이고 작업일만 꼭 받는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val tool = client.tool("list_work_orders")

                // then
                assertThat(tool.annotations().readOnlyHint()).isTrue()
                assertThat(tool.inputSchema()["required"] as List<*>).containsExactly("workDate")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 설비로 부르면 오류 결과에 EQUIPMENT_NOT_FOUND 와 그 설비 코드를 담는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = client.call("list_work_orders", mapOf("workDate" to "2026-11-24", "equipmentCode" to "eq99"))

                // then
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result)).isEqualTo("EQUIPMENT_NOT_FOUND: 설비를 찾을 수 없습니다 (eq99)")
            }

            @Test
            fun `작업일의 모양이 틀리면 오류 결과에 INVALID_REQUEST 와 그 값을 담는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = client.call("list_work_orders", mapOf("workDate" to "11월 24일"))

                // then
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result))
                    .isEqualTo("INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (workDate 는 2026-12-04 모양이어야 합니다: 11월 24일)")
            }
        }
    }
}
