package com.minierp.core.mcp.defect.tool

import com.minierp.core.foundation.support.McpTestClient
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.quality.fixture.DefectSummarySeed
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
 * MCP 클라이언트로 실제 포트의 /mcp 에 붙어 불량 요약 도구를 부른다(docs/domain/scenarios/defect-summary.md).
 * 서버는 다른 트랜잭션에서 읽으므로 준비 데이터를 실제로 커밋하고 끝난 뒤 지운다.
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DefectToolsTest {

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var defectSummarySeed: DefectSummarySeed

    @Autowired
    lateinit var jsonMapper: JsonMapper

    @LocalServerPort
    var port: Int = 0

    private lateinit var client: McpTestClient

    @BeforeEach
    fun `클라이언트를 붙인다`() {
        client = McpTestClient(port, jsonMapper)
    }

    @AfterEach
    fun `붙은 것을 끊고 넣은 것을 지운다`() {
        client.close()
        masterFixture.계획과_기준정보를_지운다()
    }

    @Nested
    @DisplayName("get_defect_summary - 작업일의 범위에서 기준별 불량률과 예상과의 차이를 본다")
    inner class GetDefectSummary {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `설비로 묶으면 불량률이 높은 순서로 예상과의 차이와 초기허용불량을 주고 합계를 함께 준다`() {
                // given: 시나리오의 공장
                defectSummarySeed.시나리오_공장()

                // when
                val result = client.call("get_defect_summary", mapOf("fromDate" to "2026-11-24", "toDate" to "2026-11-24", "groupBy" to "EQUIPMENT"))

                // then: DEF-02, DEF-03, DEF-06, DEF-07
                assertThat(result.isError()).isNotEqualTo(true)
                val body = client.bodyOf(result)
                assertThat(body["groupBy"].asString()).isEqualTo("EQUIPMENT")
                val lines = body["lines"]
                assertThat(lines.toList().map { it["groupKey"].asString() }).containsExactly("eq05", "eq03")
                val eq03 = lines[1]
                assertThat(eq03["producedQty"].asLong()).isEqualTo(1000)
                assertThat(eq03["defectQty"].asLong()).isEqualTo(70)
                assertThat(eq03["defectRate"].decimalValue()).isEqualByComparingTo("0.0700")
                assertThat(eq03["expectedDefectRate"].decimalValue()).isEqualByComparingTo("0.0500")
                assertThat(eq03["rateGap"].decimalValue()).isEqualByComparingTo("0.0200")
                assertThat(eq03["startupScrapQty"].asLong()).isEqualTo(20)
                val total = body["total"]
                assertThat(total["producedQty"].asLong()).isEqualTo(1200)
                assertThat(total["defectRate"].decimalValue()).isEqualByComparingTo("0.0917")
                assertThat(total["expectedDefectRate"].decimalValue()).isEqualByComparingTo("0.0583")
            }

            @Test
            fun `설비로 거르고 불량 유형으로 묶으면 그 설비가 만든 수량을 분모로 유형마다 주고 예상은 비운다`() {
                // given: 시나리오의 공장
                defectSummarySeed.시나리오_공장()

                // when
                val result = client.call(
                    "get_defect_summary",
                    mapOf("fromDate" to "2026-11-24", "toDate" to "2026-11-24", "groupBy" to "DEFECT_TYPE", "equipmentCode" to "eq03"),
                )

                // then: DEF-04, DEF-05
                val lines = client.bodyOf(result)["lines"]
                // JSON 은 끝의 0 을 떼므로 값으로 견준다
                assertThat(lines.toList().map { it["groupKey"].asString() to it["defectRate"].decimalValue().stripTrailingZeros().toPlainString() })
                    .containsExactly("SHORT" to "0.05", "STARTUP" to "0.02")
                assertThat(lines[0]["expectedDefectRate"].isNull).isTrue()
            }

            @Test
            fun `목록에서 불량 요약 도구는 읽기만 한다고 보이고 기간과 기준만 꼭 받는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val tool = client.tool("get_defect_summary")

                // then
                assertThat(tool.annotations().readOnlyHint()).isTrue()
                assertThat(tool.inputSchema()["required"] as List<*>).containsExactlyInAnyOrder("fromDate", "toDate", "groupBy")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `모르는 기준이면 INVALID_REQUEST 에 받을 수 있는 기준과 그 값을 담는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = client.call("get_defect_summary", mapOf("fromDate" to "2026-11-24", "toDate" to "2026-11-24", "groupBy" to "SHIFT"))

                // then
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result))
                    .isEqualTo("INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (groupBy 는 LINE, EQUIPMENT, ITEM, DEFECT_TYPE 가운데 하나여야 합니다: SHIFT)")
            }

            @Test
            fun `기간이 31 작업일을 넘으면 INVALID_REQUEST 를 돌려준다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = client.call("get_defect_summary", mapOf("fromDate" to "2026-11-01", "toDate" to "2026-12-02", "groupBy" to "LINE"))

                // then
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result))
                    .isEqualTo("INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (기간은 31 작업일을 넘을 수 없습니다: 2026-11-01 ~ 2026-12-02)")
            }

            @Test
            fun `끝 작업일이 시작보다 앞이면 INVALID_REQUEST 에 두 날짜를 담는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = client.call("get_defect_summary", mapOf("fromDate" to "2026-11-25", "toDate" to "2026-11-24", "groupBy" to "LINE"))

                // then
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result))
                    .isEqualTo("INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (toDate 는 fromDate 보다 앞설 수 없습니다: 2026-11-25 ~ 2026-11-24)")
            }

            @Test
            fun `날짜와 기준이 함께 틀리면 틀린 것을 모두 한 번에 담는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = client.call("get_defect_summary", mapOf("fromDate" to "bad", "toDate" to "2026-11-24", "groupBy" to "SHIFT"))

                // then: 하나를 고치고 다시 불러 다음 것을 알게 되지 않게 한다
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result)).isEqualTo(
                    "INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (fromDate 는 2026-12-04 모양이어야 합니다: bad, " +
                        "groupBy 는 LINE, EQUIPMENT, ITEM, DEFECT_TYPE 가운데 하나여야 합니다: SHIFT)",
                )
            }

            @Test
            fun `없는 품목으로 거르면 ITEM_NOT_FOUND 와 그 품목 코드를 담는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = client.call(
                    "get_defect_summary",
                    mapOf("fromDate" to "2026-11-24", "toDate" to "2026-11-24", "groupBy" to "LINE", "itemCode" to "X-NOPE"),
                )

                // then
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result)).isEqualTo("ITEM_NOT_FOUND: 품목을 찾을 수 없습니다 (X-NOPE)")
            }

            @Test
            fun `없는 설비로 거르면 EQUIPMENT_NOT_FOUND 와 그 설비 코드를 담는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = client.call(
                    "get_defect_summary",
                    mapOf("fromDate" to "2026-11-24", "toDate" to "2026-11-24", "groupBy" to "LINE", "equipmentCode" to "eq99"),
                )

                // then
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result)).isEqualTo("EQUIPMENT_NOT_FOUND: 설비를 찾을 수 없습니다 (eq99)")
            }
        }
    }
}
