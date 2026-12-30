package com.minierp.core.mcp.equipment.tool

import com.minierp.core.auth.infrastructure.AccessTokenIssuer
import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.McpTestClient
import com.minierp.core.mcp.fixture.McpCallerFixture
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.production.domain.EquipmentStatus
import com.minierp.core.mes.production.fixture.WorkOrderSeed
import com.minierp.core.mes.production.service.EquipmentStatusLogService
import com.minierp.core.mes.workorder.service.WorkOrderService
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
 * MCP 클라이언트로 실제 포트의 /mcp 에 붙어 설비 도구 둘을 부른다.
 * 서버는 다른 트랜잭션에서 읽으므로 준비 데이터를 실제로 커밋하고 끝난 뒤 지운다. 지금은 2026-11-23 09:00 이다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EquipmentToolsTest {

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var workOrderSeed: WorkOrderSeed

    @Autowired
    lateinit var equipmentStatusLogService: EquipmentStatusLogService

    @Autowired
    lateinit var workOrderService: WorkOrderService

    @Autowired
    lateinit var jsonMapper: JsonMapper

    @Autowired
    lateinit var accessTokenIssuer: AccessTokenIssuer

    @Autowired
    lateinit var mcpCallerFixture: McpCallerFixture

    @LocalServerPort
    var port: Int = 0

    private lateinit var client: McpTestClient
    private var eq03: Long = 0

    @BeforeEach
    fun `사출 1라인에 eq03 과 eq04 를 놓고 클라이언트를 붙인다`() {
        val lineId = masterFixture.라인("사출 1라인", "INJECTION")
        eq03 = masterFixture.라인의_설비(lineId, "eq03")
        masterFixture.라인의_설비(lineId, "eq04")
        client = McpTestClient(port, jsonMapper, accessTokenIssuer, mcpCallerFixture)
    }

    @AfterEach
    fun `붙은 것을 끊고 넣은 것을 지운다`() {
        client.close()
        masterFixture.계획과_기준정보를_지운다()
    }

    @Nested
    @DisplayName("list_equipment - 라인과 설비, 지금 상태와 진행 중인 작업지시를 본다")
    inner class ListEquipment {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `라인마다 설비의 지금 상태와 도는 작업지시를 돌려주고 상태 기록이 없는 설비는 상태를 비운다`() {
                // given: eq03 이 08:40 에 히터 단선으로 멈췄고 작업지시 하나가 도는 중이다. eq04 는 아무 기록이 없다
                val workOrder = workOrderSeed.작업지시들(eq03, cavityCount = 2, plannedQtys = listOf(104)).single()
                workOrderService.markRunning(workOrder.workOrderId)
                equipmentStatusLogService.record(eq03, 1, EquipmentStatus.DOWN, LocalDateTime.of(2026, 11, 23, 8, 40), "히터 단선")

                // when
                val result = client.call("list_equipment")

                // then
                assertThat(result.isError()).isNotEqualTo(true)
                val body = client.bodyOf(result)
                assertThat(body["at"].asString()).isEqualTo("2026-11-23T09:00:00")
                val line = body["lines"].single { it["lineName"].asString() == "사출 1라인" }
                assertThat(line["lineType"].asString()).isEqualTo("INJECTION")
                val equipment = line["equipment"]
                assertThat(equipment.toList().map { it["equipmentCode"].asString() }).containsExactly("eq03", "eq04")
                assertThat(equipment[0]["status"].asString()).isEqualTo("DOWN")
                assertThat(equipment[0]["statusSince"].asString()).isEqualTo("2026-11-23T08:40:00")
                assertThat(equipment[0]["reason"].asString()).isEqualTo("히터 단선")
                assertThat(equipment[0]["currentWorkOrder"]["workOrderNo"].asString()).isEqualTo("WO-20261124-${workOrder.workOrderId}")
                assertThat(equipment[0]["currentWorkOrder"]["status"].asString()).isEqualTo("RUNNING")
                assertThat(equipment[0]["currentWorkOrder"]["itemCode"].asString()).isEqualTo("S-LH")
                assertThat(equipment[0]["currentWorkOrder"]["plannedQty"].asLong()).isEqualTo(104)
                assertThat(equipment[0]["currentWorkOrder"]["producedQty"].asLong()).isEqualTo(0)
                assertThat(equipment[1]["status"].isNull).isTrue()
                assertThat(equipment[1]["currentWorkOrder"].isNull).isTrue()
            }

            @Test
            fun `목록에서 설비 도구 둘은 읽기만 한다고 보이고 상태 이력은 설비와 구간을 꼭 받는다`() {
                // given: 따로 준비할 것이 없다. 목록은 데이터와 관계없다

                // when
                val list = client.tool("list_equipment")
                val history = client.tool("get_equipment_status_history")

                // then
                assertThat(list.annotations().readOnlyHint()).isTrue()
                assertThat(history.annotations().readOnlyHint()).isTrue()
                assertThat(history.inputSchema()["required"] as List<*>).containsExactlyInAnyOrder("equipmentCode", "from", "to")
            }
        }
    }

    @Nested
    @DisplayName("get_equipment_status_history - 설비 하나의 상태 변화와 정지 사유를 본다")
    inner class GetEquipmentStatusHistory {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `구간에 걸친 상태를 시작의 순서로 정지 사유와 함께 돌려준다`() {
                // given: eq03 이 07시부터 돌다 08:40 에 멈췄고 아직 멈춰 있다
                equipmentStatusLogService.record(eq03, 1, EquipmentStatus.RUNNING, LocalDateTime.of(2026, 11, 23, 7, 0), null)
                equipmentStatusLogService.record(eq03, 2, EquipmentStatus.DOWN, LocalDateTime.of(2026, 11, 23, 8, 40), "히터 단선")

                // when
                val result = client.call(
                    "get_equipment_status_history",
                    mapOf("equipmentCode" to "eq03", "from" to "2026-11-23T08:00", "to" to "2026-11-23T09:00"),
                )

                // then: 끝이 비어 있는 것이 지금 상태다
                assertThat(result.isError()).isNotEqualTo(true)
                val body = client.bodyOf(result)
                assertThat(body["equipmentCode"].asString()).isEqualTo("eq03")
                val changes = body["changes"]
                assertThat(changes.toList().map { it["status"].asString() }).containsExactly("RUNNING", "DOWN")
                assertThat(changes[0]["endedAt"].asString()).isEqualTo("2026-11-23T08:40:00")
                assertThat(changes[1]["startedAt"].asString()).isEqualTo("2026-11-23T08:40:00")
                assertThat(changes[1]["endedAt"].isNull).isTrue()
                assertThat(changes[1]["reason"].asString()).isEqualTo("히터 단선")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 설비로 부르면 오류 결과에 EQUIPMENT_NOT_FOUND 와 그 설비 코드를 담는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = client.call(
                    "get_equipment_status_history",
                    mapOf("equipmentCode" to "eq99", "from" to "2026-11-23T08:00", "to" to "2026-11-23T09:00"),
                )

                // then
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result)).isEqualTo("EQUIPMENT_NOT_FOUND: 설비를 찾을 수 없습니다 (eq99)")
            }

            @Test
            fun `구간의 끝이 시작보다 이르면 오류 결과에 INVALID_REQUEST 와 그 까닭을 담는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = client.call(
                    "get_equipment_status_history",
                    mapOf("equipmentCode" to "eq03", "from" to "2026-11-23T09:00", "to" to "2026-11-23T08:00"),
                )

                // then
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result)).isEqualTo("INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (to 는 from 보다 늦어야 합니다)")
            }
        }
    }
}
