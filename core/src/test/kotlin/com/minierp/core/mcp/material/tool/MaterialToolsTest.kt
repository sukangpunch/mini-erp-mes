package com.minierp.core.mcp.material.tool

import com.minierp.core.auth.infrastructure.AccessTokenIssuer
import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.McpTestClient
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mcp.fixture.McpCallerFixture
import com.minierp.core.mes.material.fixture.MaterialFixture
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
import java.time.LocalDateTime

/**
 * MCP 클라이언트로 실제 포트의 /mcp 에 붙어 자재 투입 도구를 부른다. 시나리오는 docs/domain/scenarios/material-charges.md 다.
 * 서버는 다른 트랜잭션에서 읽으므로 준비 데이터를 실제로 커밋하고 끝난 뒤 지운다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MaterialToolsTest {

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var materialFixture: MaterialFixture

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
    fun `시나리오의 공장을 넣고 클라이언트를 붙인다`() {
        val eq03 = masterFixture.사출기("eq03")
        val eq07 = masterFixture.사출기("eq07")
        val resinId = masterFixture.원자재("R-ASA", "수지 ASA")
        val batchId = masterFixture.원자재("R-MB-BK", "마스터배치 흑색")
        materialFixture.입고_기록_없는_LOT("LOT-A", resinId)
        materialFixture.입고_기록_없는_LOT("LOT-B", resinId)
        materialFixture.입고_기록_없는_LOT("LOT-MB-1", batchId)
        materialFixture.투입(eq03, 10, "LOT-MB-1", "5", at(8, 0))
        materialFixture.투입(eq03, 11, "LOT-A", "25", at(10, 0))
        materialFixture.투입(eq03, 12, "LOT-B", "25", at(15, 30))
        materialFixture.투입(eq03, 13, "LOT-B", "25", at(16, 0))
        materialFixture.투입(eq07, 5, "LOT-B", "25", at(15, 0))
        client = McpTestClient(port, jsonMapper, accessTokenIssuer, mcpCallerFixture)
    }

    @AfterEach
    fun `붙은 것을 끊고 넣은 것을 지운다`() {
        client.close()
        masterFixture.계획과_기준정보를_지운다()
    }

    @Nested
    @DisplayName("get_material_charges - 설비 하나에 부은 LOT 를 구간으로 본다")
    inner class GetMaterialCharges {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `구간 안의 투입과 자재마다 구간 직전의 투입을 시각의 순서로 돌려준다 (MCH-02, MCH-03, MCH-04)`() {
                // given: 공장은 @BeforeEach 에서 넣는다

                // when
                val result = client.call("get_material_charges", mapOf("equipmentCode" to "eq03", "from" to "2026-11-24T14:00", "to" to "2026-11-24T18:00"))

                // then
                assertThat(result.isError()).isNotEqualTo(true)
                val body = client.bodyOf(result)
                assertThat(body["equipmentCode"].asString()).isEqualTo("eq03")
                val charges = body["charges"].toList()
                assertThat(charges.map { it["lotNo"].asString() to it["beforeRange"].asBoolean() })
                    .containsExactly("LOT-MB-1" to true, "LOT-A" to true, "LOT-B" to false, "LOT-B" to false)
                assertThat(charges.map { it["chargeSeq"].asLong() }).containsExactly(10L, 11L, 12L, 13L)
                val first = charges.first()
                assertThat(first["chargedAt"].asString()).isEqualTo("2026-11-24T08:00:00")
                assertThat(first["materialCode"].asString()).isEqualTo("R-MB-BK")
                assertThat(first["materialName"].asString()).isEqualTo("마스터배치 흑색")
                assertThat(first["kg"].decimalValue()).isEqualByComparingTo("5")
                assertThat(first["received"].asBoolean()).isFalse()
                assertThat(first["supplierName"].isNull).isTrue()
                assertThat(first["receivedAt"].isNull).isTrue()
            }

            @Test
            fun `투입이 없는 구간이면 빈 목록이다 (MCH-05)`() {
                // given: eq07 은 15:00 에 처음 부었다

                // when
                val result = client.call("get_material_charges", mapOf("equipmentCode" to "eq07", "from" to "2026-11-24T06:00", "to" to "2026-11-24T12:00"))

                // then
                assertThat(result.isError()).isNotEqualTo(true)
                assertThat(client.bodyOf(result)["charges"].toList()).isEmpty()
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 설비로 부르면 오류 결과에 EQUIPMENT_NOT_FOUND 와 그 설비 코드를 담는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = client.call("get_material_charges", mapOf("equipmentCode" to "eq99", "from" to "2026-11-24T14:00", "to" to "2026-11-24T18:00"))

                // then
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result)).isEqualTo("EQUIPMENT_NOT_FOUND: 설비를 찾을 수 없습니다 (eq99)")
            }

            @Test
            fun `구간의 끝이 시작보다 앞이면 오류 결과에 INVALID_REQUEST 와 그 까닭을 담는다`() {
                // given: MCH-05. 18:00 ~ 14:00 은 거꾸로 된 구간이다

                // when
                val result = client.call("get_material_charges", mapOf("equipmentCode" to "eq03", "from" to "2026-11-24T18:00", "to" to "2026-11-24T14:00"))

                // then
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result)).isEqualTo("INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (to 는 from 보다 늦어야 합니다)")
            }

            @Test
            fun `구간이 7일을 넘으면 오류 결과에 INVALID_REQUEST 와 그 까닭을 담는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = client.call("get_material_charges", mapOf("equipmentCode" to "eq03", "from" to "2026-11-24T00:00", "to" to "2026-12-02T00:00"))

                // then
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result)).isEqualTo("INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (구간은 7일을 넘을 수 없습니다)")
            }
        }
    }

    private fun at(
        hour: Int,
        minute: Int,
    ): LocalDateTime = LocalDateTime.of(2026, 11, 24, hour, minute)
}
