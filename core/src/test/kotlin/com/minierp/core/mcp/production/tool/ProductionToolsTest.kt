package com.minierp.core.mcp.production.tool

import com.minierp.core.auth.infrastructure.AccessTokenIssuer
import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.McpTestClient
import com.minierp.core.mcp.fixture.McpCallerFixture
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.production.fixture.ProcessTrendSeed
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
 * MCP 클라이언트로 실제 포트의 /mcp 에 붙어 공정값 추이 도구를 부른다(docs/domain/scenarios/process-trend.md).
 * 서버는 다른 트랜잭션에서 읽으므로 준비 데이터를 실제로 커밋하고 끝난 뒤 지운다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ProductionToolsTest {

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var processTrendSeed: ProcessTrendSeed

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
    @DisplayName("get_process_trend - 설비나 작업지시의 공정값을 시간 칸마다 본다")
    inner class GetProcessTrend {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `설비를 1시간 칸으로 보면 사이클이 없는 칸도 주고 칸마다와 기간 전체의 평균 최소 최대를 준다`() {
                // given: 시나리오의 공장
                processTrendSeed.시나리오_공장()

                // when
                val result = client.call(
                    "get_process_trend",
                    mapOf("bucket" to "HOUR", "equipmentCode" to "eq05", "fromDate" to "2026-12-01", "toDate" to "2026-12-01"),
                )

                // then: PTR-01, PTR-03, PTR-06, PTR-07. 전체의 금형 온도 평균은 다섯 사이클의 평균 61.4 다
                assertThat(result.isError()).isNotEqualTo(true)
                val body = client.bodyOf(result)
                assertThat(body["equipmentCode"].asString()).isEqualTo("eq05")
                val buckets = body["buckets"]
                assertThat(buckets.size()).isEqualTo(24)
                assertThat(buckets[0]["start"].asString()).isEqualTo("2026-12-01T06:00:00")
                assertThat(buckets[0]["cycleCount"].asLong()).isZero()
                assertThat(buckets[0]["values"]["moldTemp"]["avg"].isNull).isTrue()
                val ten = buckets[4]
                assertThat(ten["start"].asString()).isEqualTo("2026-12-01T10:00:00")
                assertThat(ten["cycleCount"].asLong()).isEqualTo(3)
                assertThat(ten["values"]["moldTemp"]["avg"].decimalValue()).isEqualByComparingTo("55")
                assertThat(ten["values"]["moldTemp"]["min"].decimalValue()).isEqualByComparingTo("45")
                assertThat(ten["values"]["moldTemp"]["max"].decimalValue()).isEqualByComparingTo("60")
                assertThat(ten["values"].propertyNames()).hasSize(8)
                val total = body["total"]
                assertThat(total["cycleCount"].asLong()).isEqualTo(5)
                assertThat(total["values"]["moldTemp"]["avg"].decimalValue()).isEqualByComparingTo("61.4")
                assertThat(total["values"]["injectionPressure"]["avg"].decimalValue()).isEqualByComparingTo("102.4")
            }

            @Test
            fun `교대 칸으로 보면 주간과 야간의 두 칸이다`() {
                // given: 시나리오의 공장
                processTrendSeed.시나리오_공장()

                // when
                val result = client.call(
                    "get_process_trend",
                    mapOf("bucket" to "SHIFT", "equipmentCode" to "eq05", "fromDate" to "2026-12-01", "toDate" to "2026-12-01"),
                )

                // then: PTR-02
                val buckets = client.bodyOf(result)["buckets"]
                assertThat(buckets.toList().map { it["shift"].asString() to it["cycleCount"].asLong() }).containsExactly("DAY" to 3L, "NIGHT" to 2L)
            }

            @Test
            fun `공정값을 고르면 칸과 전체에 고른 것만 담는다`() {
                // given: 시나리오의 공장
                processTrendSeed.시나리오_공장()

                // when
                val result = client.call(
                    "get_process_trend",
                    mapOf(
                        "bucket" to "HOUR", "equipmentCode" to "eq05", "fromDate" to "2026-12-01", "toDate" to "2026-12-01",
                        "values" to listOf("moldTemp"),
                    ),
                )

                // then: PTR-04
                val body = client.bodyOf(result)
                assertThat(body["buckets"][4]["values"].propertyNames()).containsExactly("moldTemp")
                assertThat(body["total"]["values"].propertyNames()).containsExactly("moldTemp")
            }

            @Test
            fun `작업지시로 보면 그 작업일을 기간으로 하고 같은 설비의 다른 작업지시는 세지 않는다`() {
                // given: 같은 날 eq05 의 B 가 10시에 세 번 찍었다
                val refs = processTrendSeed.시나리오_공장()

                // when
                val result = client.call("get_process_trend", mapOf("bucket" to "HOUR", "workOrderNo" to refs.workOrderDNo))

                // then: PTR-01
                val body = client.bodyOf(result)
                assertThat(body["workOrderNo"].asString()).isEqualTo(refs.workOrderDNo)
                assertThat(body["fromDate"].asString()).isEqualTo("2026-12-01")
                assertThat(body["buckets"].size()).isEqualTo(24)
                assertThat(body["buckets"][13]["cycleCount"].asLong()).isEqualTo(2)
                assertThat(body["total"]["cycleCount"].asLong()).isEqualTo(2)
            }

            @Test
            fun `조립 설비는 사이클 타임만 있고 나머지 공정값은 비어 있다`() {
                // given: 조립 설비 eq18 은 10시에 사이클 타임 30초로 한 번 찍었다
                processTrendSeed.시나리오_공장()

                // when
                val result = client.call(
                    "get_process_trend",
                    mapOf("bucket" to "HOUR", "equipmentCode" to "eq18", "fromDate" to "2026-12-01", "toDate" to "2026-12-01"),
                )

                // then: PTR-05
                val ten = client.bodyOf(result)["buckets"][4]
                assertThat(ten["values"]["cycleTimeSec"]["avg"].decimalValue()).isEqualByComparingTo("30")
                assertThat(ten["values"]["moldTemp"]["avg"].isNull).isTrue()
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `모르는 공정값의 이름과 칸의 크기는 받은 값과 함께 INVALID_REQUEST 로 한 번에 알린다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = client.call(
                    "get_process_trend",
                    mapOf("bucket" to "DAY", "equipmentCode" to "eq05", "fromDate" to "2026-12-01", "toDate" to "2026-12-01", "values" to listOf("temp")),
                )

                // then: PTR-08
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result)).isEqualTo(
                    "INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (bucket 은 HOUR, SHIFT 가운데 하나여야 합니다: DAY, " +
                        "values 는 cycleTimeSec, barrelTemp, moldTemp, hopperTemp, injectionPressure, injectionSpeed, fillingTimeSec, cushion " +
                        "가운데에서 골라야 합니다: temp)",
                )
            }

            @Test
            fun `1시간 칸으로 8 작업일을 보면 INVALID_REQUEST 다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = client.call(
                    "get_process_trend",
                    mapOf("bucket" to "HOUR", "equipmentCode" to "eq05", "fromDate" to "2026-12-01", "toDate" to "2026-12-08"),
                )

                // then: PTR-08
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result))
                    .isEqualTo("INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (HOUR 칸의 기간은 7 작업일을 넘을 수 없습니다: 2026-12-01 ~ 2026-12-08)")
            }

            @Test
            fun `작업지시에 기간을 함께 주면 INVALID_REQUEST 다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = client.call("get_process_trend", mapOf("bucket" to "HOUR", "workOrderNo" to "WO-1", "fromDate" to "2026-12-01"))

                // then: PTR-01
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result)).isEqualTo(
                    "INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (작업지시로 볼 때는 fromDate 와 toDate 를 주지 않습니다: fromDate=2026-12-01, toDate=없음)",
                )
            }

            @Test
            fun `없는 설비면 EQUIPMENT_NOT_FOUND 와 그 설비 코드를 담는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = client.call(
                    "get_process_trend",
                    mapOf("bucket" to "HOUR", "equipmentCode" to "eq99", "fromDate" to "2026-12-01", "toDate" to "2026-12-01"),
                )

                // then
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result)).isEqualTo("EQUIPMENT_NOT_FOUND: 설비를 찾을 수 없습니다 (eq99)")
            }

            @Test
            fun `없는 작업지시면 WORK_ORDER_NOT_FOUND 와 그 번호를 담는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = client.call("get_process_trend", mapOf("bucket" to "HOUR", "workOrderNo" to "WO-0"))

                // then
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result)).isEqualTo("WORK_ORDER_NOT_FOUND: 작업지시를 찾을 수 없습니다 (WO-0)")
            }
        }
    }
}
