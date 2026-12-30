package com.minierp.core.mcp.workorder.tool

import com.minierp.core.auth.infrastructure.AccessTokenIssuer
import com.minierp.core.change.domain.ChangeRequestStatus
import com.minierp.core.change.fixture.ChangeRequestFixture
import com.minierp.core.change.mapper.ChangeRequestMapper
import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.fixture.GameClockFixture
import com.minierp.core.gameclock.support.GameClock
import com.minierp.core.mes.workorder.mapper.WorkOrderMapper
import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.McpTestClient
import com.minierp.core.mcp.fixture.McpCallerFixture
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.production.domain.ProductionResult
import com.minierp.core.mes.production.domain.ResultStatus
import com.minierp.core.mes.production.fixture.WorkOrderSeed
import com.minierp.core.mes.production.mapper.ProductionResultMapper
import com.minierp.core.mes.workorder.fixture.WorkOrderChangeSeed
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
import java.time.LocalDate
import java.time.LocalDateTime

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
    lateinit var changeSeed: WorkOrderChangeSeed

    @Autowired
    lateinit var productionResultMapper: ProductionResultMapper

    @Autowired
    lateinit var jsonMapper: JsonMapper

    @Autowired
    lateinit var accessTokenIssuer: AccessTokenIssuer

    @Autowired
    lateinit var mcpCallerFixture: McpCallerFixture

    @Autowired
    lateinit var changeRequestMapper: ChangeRequestMapper

    @Autowired
    lateinit var workOrderMapper: WorkOrderMapper

    @Autowired
    lateinit var gameClock: GameClock

    @Autowired
    lateinit var gameClockFixture: GameClockFixture

    @Autowired
    lateinit var changeRequestFixture: ChangeRequestFixture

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

    @Nested
    @DisplayName("preview_work_order_change - 작업지시를 옮겼을 때의 자리와 영향을 계산한다")
    inner class PreviewWorkOrderChange {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `시작 전 작업지시를 다른 설비로 옮기면 그 설비의 그날 마지막 작업 뒤에 그 설비의 사이클 타임으로 붙는다`() {
                // given: WOC-01-1, WOC-02-1. eq03 의 B(600개)를 eq05 로 옮긴다. eq05 에는 같은 금형의 C 가 19:00 까지 있다
                val refs = changeSeed.고장_난_설비의_작업지시()

                // when
                val result = preview(refs.b, "eq05", "2026-11-24")

                // then: 300사이클 x 50초 = 4시간 10분. 같은 금형이 올라가 있어 셋업이 없다
                assertThat(result.isError()).isNotEqualTo(true)
                val body = client.bodyOf(result)
                assertThat(body["workOrderNo"].asString()).isEqualTo(refs.b)
                assertThat(body["from"]["equipmentCode"].asString()).isEqualTo("eq03")
                assertThat(body["from"]["startAt"].asString()).isEqualTo("2026-11-24T08:00:00")
                assertThat(body["to"]["equipmentCode"].asString()).isEqualTo("eq05")
                assertThat(body["to"]["workDate"].asString()).isEqualTo("2026-11-24")
                assertThat(body["to"]["startAt"].asString()).isEqualTo("2026-11-24T19:00:00")
                assertThat(body["to"]["endAt"].asString()).isEqualTo("2026-11-24T23:10:00")
                assertThat(body["needsSetup"].asBoolean()).isFalse()
                assertThat(body["waitingAssemblies"].toList()).isEmpty()
                assertThat(body["salesOrder"]["orderNo"].asString()).isEqualTo(refs.orderNo)
                assertThat(body["salesOrder"]["dueDate"].asString()).isEqualTo("2026-11-27")
                assertThat(body["dueAtRisk"].asBoolean()).isFalse()
            }

            @Test
            fun `사출을 그 성형품을 쓸 조립의 날로 옮기면 받고 기다리게 되는 조립을 영향으로 보여 준다`() {
                // given: WOC-03-1. 사출 B 는 11-24, 조립 D 는 11-25 다
                val refs = changeSeed.고장_난_설비의_작업지시()

                // when: B 를 11-25 의 eq05 로 옮긴다. eq05 의 그날은 비어 있고 전날 마지막 작업(C)의 금형이 같다
                val result = preview(refs.b, "eq05", "2026-11-25")

                // then: D 는 그대로이고 성형품을 기다린다
                assertThat(result.isError()).isNotEqualTo(true)
                val body = client.bodyOf(result)
                assertThat(body["to"]["startAt"].asString()).isEqualTo("2026-11-25T06:00:00")
                assertThat(body["to"]["endAt"].asString()).isEqualTo("2026-11-25T10:10:00")
                assertThat(body["waitingAssemblies"].toList().map { it["workOrderNo"].asString() }).containsExactly(refs.d)
                assertThat(body["waitingAssemblies"][0]["equipmentCode"].asString()).isEqualTo("as01")
                assertThat(body["dueAtRisk"].asBoolean()).isFalse()
            }

            @Test
            fun `성형품을 기다리는 조립을 같은 날 다른 조립기로 옮기는 것은 당기는 것이 아니라 받는다`() {
                // given: WOC-05-2. 사출이 11-25 에 이어 붙어 조립 D(11-25, as01)가 성형품을 기다린다
                val refs = changeSeed.고장_난_설비의_작업지시()
                changeSeed.사출_작업지시를_더한다(refs, refs.eq03, LocalDateTime.of(2026, 11, 25, 6, 0), LocalDateTime.of(2026, 11, 25, 8, 0))
                changeSeed.조립기를_더한다(refs, "as02")

                // when
                val result = preview(refs.d, "as02", "2026-11-25")

                // then: as02 는 비어 있어 셋업 60분 뒤 600사이클 x 30초
                assertThat(result.isError()).isNotEqualTo(true)
                val body = client.bodyOf(result)
                assertThat(body["to"]["startAt"].asString()).isEqualTo("2026-11-25T06:00:00")
                assertThat(body["to"]["endAt"].asString()).isEqualTo("2026-11-25T12:00:00")
                assertThat(body["needsSetup"].asBoolean()).isTrue()
            }

            @Test
            fun `옮긴 작업 때문에 다른 작업지시에 계획에 없던 셋업이 생기면 그 작업지시를 영향으로 보여 준다`() {
                // given: WOC-11-1. eq03 에 P(M-02, 06:00 ~ 07:30), B(M-01), X(M-01, 12:00 ~ 14:00)
                val refs = changeSeed.고장_난_설비의_작업지시()
                val m02 = changeSeed.금형_M02를_더한다(refs)
                changeSeed.사출_작업지시를_더한다(refs, refs.eq03, DAY.atTime(6, 0), DAY.atTime(7, 30), moldId = m02)
                val x = changeSeed.사출_작업지시를_더한다(refs, refs.eq03, DAY.atTime(12, 0), DAY.atTime(14, 0))

                // when
                val result = preview(refs.b, "eq05", "2026-11-24")

                // then: B 가 빠지면 X 는 P 뒤라 금형을 바꿔 달아야 한다. X 의 시각은 그대로다
                assertThat(result.isError()).isNotEqualTo(true)
                val added = client.bodyOf(result)["setupAddedWorkOrders"].toList()
                assertThat(added.map { it["workOrderNo"].asString() to it["equipmentCode"].asString() }).containsExactly(x to "eq03")
            }

            @Test
            fun `옮겨 갈 설비의 앞 작업이 계획을 넘겨 돌고 있으면 남은 양으로 끝을 어림해 그 뒤에 붙인다`() {
                // given: WOC-12-1. 지금은 11-23 09:00. eq05 의 E(600개)는 08:00 에 끝날 계획이었는데 40개만 만들고 돈다
                val refs = changeSeed.고장_난_설비의_작업지시()
                val e = changeSeed.사출_작업지시를_더한다(refs, refs.eq05, TODAY.atTime(6, 0), TODAY.atTime(8, 0))
                changeSeed.진행_중으로_바꾼다(e)
                changeSeed.실적을_넣는다(e, cycleCount = 20)

                // when
                val result = preview(refs.b, "eq05", "2026-11-23")

                // then: 09:00 + 280사이클 x 50초 = 12:53:20 에 시작해 4시간 10분
                assertThat(result.isError()).isNotEqualTo(true)
                val to = client.bodyOf(result)["to"]
                assertThat(to["startAt"].asString()).isEqualTo("2026-11-23T12:53:20")
                assertThat(to["endAt"].asString()).isEqualTo("2026-11-23T17:03:20")
            }

            @Test
            fun `늦게 도는 작업 뒤에 기다리는 작업이 있으면 그 끝도 늦은 만큼 밀어 그 뒤에 붙인다`() {
                // given: WOC-12-2. WOC-12-1 의 E 뒤에 F(08:00 ~ 10:00)가 기다린다. E 는 4시간 53분 20초 늦다
                val refs = changeSeed.고장_난_설비의_작업지시()
                val e = changeSeed.사출_작업지시를_더한다(refs, refs.eq05, TODAY.atTime(6, 0), TODAY.atTime(8, 0))
                changeSeed.진행_중으로_바꾼다(e)
                changeSeed.실적을_넣는다(e, cycleCount = 20)
                changeSeed.사출_작업지시를_더한다(refs, refs.eq05, TODAY.atTime(8, 0), TODAY.atTime(10, 0))

                // when
                val result = preview(refs.b, "eq05", "2026-11-23")

                // then: 10:00 + 4:53:20 = 14:53:20 에 시작해 4시간 10분
                assertThat(result.isError()).isNotEqualTo(true)
                val to = client.bodyOf(result)["to"]
                assertThat(to["startAt"].asString()).isEqualTo("2026-11-23T14:53:20")
                assertThat(to["endAt"].asString()).isEqualTo("2026-11-23T19:03:20")
            }

            @Test
            fun `목록에서 미리보기 도구는 읽기만 한다고 보이고 작업지시와 옮겨 갈 설비와 작업일을 꼭 받는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val tool = client.tool("preview_work_order_change")

                // then: 실행하지 않고 계산만 한다
                assertThat(tool.annotations().readOnlyHint()).isTrue()
                assertThat(tool.inputSchema()["required"] as List<*>).containsExactlyInAnyOrder("workOrderNo", "toEquipmentCode", "toWorkDate")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `찍는 중인 작업지시는 WORK_ORDER_NOT_CHANGEABLE 과 그 상태를 담는다`() {
                // given: WOC-01-2
                val refs = changeSeed.고장_난_설비의_작업지시()
                changeSeed.진행_중으로_바꾼다(refs.b)

                // when
                val result = preview(refs.b, "eq05", "2026-11-24")

                // then
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result))
                    .isEqualTo("WORK_ORDER_NOT_CHANGEABLE: 시작하지 않은 작업지시만 바꿀 수 있습니다 (${refs.b}: RUNNING)")
            }

            @Test
            fun `작업일이 끝나기 전에 다 찍을 자리가 없으면 WORK_ORDER_NO_ROOM_IN_WORK_DAY 에 계산한 끝 시각을 담는다`() {
                // given: WOC-02-2. eq05 에는 다음 날 03:00 까지 일이 있다
                val refs = changeSeed.고장_난_설비의_작업지시(cEndAt = LocalDateTime.of(2026, 11, 25, 3, 0))

                // when
                val result = preview(refs.b, "eq05", "2026-11-24")

                // then: 03:00 + 4시간 10분 = 07:10 이 작업일의 끝(06:00)을 넘는다
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result)).isEqualTo(
                    "WORK_ORDER_NO_ROOM_IN_WORK_DAY: 그 작업일 안에 들어갈 자리가 없습니다 (eq05 2026-11-24: 2026-11-25T03:00 ~ 2026-11-25T07:10)",
                )
            }

            @Test
            fun `조립을 그 사출의 다음 근무일보다 앞으로 옮기면 WORK_ORDER_ASSEMBLY_BEFORE_MOLDING 에 그 근무일을 담는다`() {
                // given: WOC-05. 사출 B 가 11-24 라 조립 D 는 11-25 부터다
                val refs = changeSeed.고장_난_설비의_작업지시()

                // when
                val result = preview(refs.d, "as01", "2026-11-24")

                // then
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result))
                    .isEqualTo("WORK_ORDER_ASSEMBLY_BEFORE_MOLDING: 조립은 그 사출의 다음 근무일 이후여야 합니다 (2026-11-25 부터)")
            }

            @Test
            fun `옮긴 시간에 같은 금형이 다른 설비에 잡혀 있으면 WORK_ORDER_MOLD_BOOKED_ON_OTHER_EQUIPMENT 다`() {
                // given: WOC-07. 11-25 06:00 ~ 12:00 에 eq03 이 같은 금형을 쓴다
                val refs = changeSeed.고장_난_설비의_작업지시()
                changeSeed.사출_작업지시를_더한다(refs, refs.eq03, LocalDateTime.of(2026, 11, 25, 6, 0), LocalDateTime.of(2026, 11, 25, 12, 0))

                // when
                val result = preview(refs.b, "eq05", "2026-11-25")

                // then
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result))
                    .isEqualTo("WORK_ORDER_MOLD_BOOKED_ON_OTHER_EQUIPMENT: 금형이 같은 시간에 다른 설비에 잡혀 있습니다 (M-01, 2026-11-25T06:00 ~ 2026-11-25T10:10)")
            }

            @Test
            fun `금형을 올릴 수 없는 설비와 쉬는 날과 같은 자리는 까닭을 모두 한 번에 담는다`() {
                // given: WOC-06, WOC-08, WOC-10
                val refs = changeSeed.고장_난_설비의_작업지시()

                // when
                val wrongEquipment = preview(refs.b, "as01", "2026-11-28")
                val samePlace = preview(refs.b, "eq03", "2026-11-24")
                val pastDay = preview(refs.b, "eq05", "2026-11-22")

                // then: 11-28 은 토요일이다. 오늘(11-23)보다 앞의 작업일에도 옮기지 않는다
                assertThat(client.errorOf(wrongEquipment)).isEqualTo(
                    "WORK_ORDER_CHANGE_NOT_ALLOWED: 그 자리로 옮길 수 없습니다 " +
                        "(as01 에는 금형 M-01 을 올릴 수 없습니다, 2026-11-28 은 근무일이 아닙니다)",
                )
                assertThat(client.errorOf(samePlace))
                    .isEqualTo("WORK_ORDER_CHANGE_NOT_ALLOWED: 그 자리로 옮길 수 없습니다 (지금과 같은 설비와 작업일입니다)")
                assertThat(client.errorOf(pastDay))
                    .isEqualTo("WORK_ORDER_CHANGE_NOT_ALLOWED: 그 자리로 옮길 수 없습니다 (2026-11-22 은 지난 작업일입니다)")
            }

            @Test
            fun `없는 작업지시와 없는 설비는 NOT_FOUND 에 그 값을 담는다`() {
                // given
                val refs = changeSeed.고장_난_설비의_작업지시()

                // when
                val noWorkOrder = preview("WO-NOPE", "eq05", "2026-11-24")
                val noEquipment = preview(refs.b, "eq99", "2026-11-24")

                // then
                assertThat(client.errorOf(noWorkOrder)).isEqualTo("WORK_ORDER_NOT_FOUND: 작업지시를 찾을 수 없습니다 (WO-NOPE)")
                assertThat(client.errorOf(noEquipment)).isEqualTo("EQUIPMENT_NOT_FOUND: 설비를 찾을 수 없습니다 (eq99)")
            }
        }

        private fun preview(
            workOrderNo: String,
            toEquipmentCode: String,
            toWorkDate: String,
        ) = client.call(
            "preview_work_order_change",
            mapOf("workOrderNo" to workOrderNo, "toEquipmentCode" to toEquipmentCode, "toWorkDate" to toWorkDate),
        )
    }

    @Nested
    @DisplayName("propose_work_order_change - 작업지시를 옮기는 변경안을 올린다")
    inner class ProposeWorkOrderChange {

        @BeforeEach
        fun `공장을 켠다`() {
            // 시계를 끈 환경이라 처음 물을 때 읽을 줄을 둔다. 앞의 테스트가 남긴 상태와 상관없이 흐르는 공장에서 시작한다
            gameClockFixture.시계(ClockChangeType.START, LocalDateTime.now(), TODAY.atTime(9, 0), 60)
            gameClock.start()
        }

        @AfterEach
        fun `변경안과 시계를 지운다`() {
            // 변경안이 부른 사람을 가리키므로 클라이언트가 그 사람을 지우기 전에 지운다
            changeRequestFixture.변경안을_지운다()
            gameClockFixture.시계를_지운다()
        }

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `다시 계산한 미리보기로 등록됨인 변경안을 남기고 번호와 미리보기를 돌려주며 시계가 멈춘다`() {
                // given: WOC-02-1 과 같은 자리
                val refs = changeSeed.고장_난_설비의_작업지시()
                val workOrderId = checkNotNull(workOrderMapper.findKeyByWorkOrderNo(refs.b)).workOrderId
                val before = workOrderMapper.findByIdForUpdate(workOrderId)

                // when
                val result = propose(refs.b, "eq05", "2026-11-24", "eq03 고장")

                // then: 작업지시는 설비, 작업일, 시각, 상태 모두 아직 그대로다
                assertThat(result.isError()).isNotEqualTo(true)
                assertThat(workOrderMapper.findByIdForUpdate(workOrderId)).isEqualTo(before)
                val body = client.bodyOf(result)
                val saved = checkNotNull(changeRequestMapper.findChangeRequest(body["changeRequestId"].asLong()))
                assertThat(body["status"].asString()).isEqualTo("PROPOSED")
                assertThat(body["preview"]["to"]["startAt"].asString()).isEqualTo("2026-11-24T19:00:00")
                assertThat(saved.status).isEqualTo(ChangeRequestStatus.PROPOSED)
                assertThat(saved.proposedBy).isEqualTo(client.userId)
                assertThat(saved.reason).isEqualTo("eq03 고장")
                assertThat(saved.previewStartAt).isEqualTo(DAY.atTime(19, 0))
                assertThat(gameClock.status().paused).isTrue()
            }

            @Test
            fun `목록에서 변경안 도구는 바꾼다고 보이고 네 값을 모두 꼭 받는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val tool = client.tool("propose_work_order_change")

                // then
                assertThat(tool.annotations().readOnlyHint()).isFalse()
                assertThat(tool.inputSchema()["required"] as List<*>).containsExactlyInAnyOrder("workOrderNo", "toEquipmentCode", "toWorkDate", "reason")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `기다리는 변경안이 있으면 CHANGE_REQUEST_WAITING 과 그 번호를 담고 새로 남기지 않는다`() {
                // given: APV-09-1
                val refs = changeSeed.고장_난_설비의_작업지시()
                val first = client.bodyOf(propose(refs.b, "eq05", "2026-11-24", "eq03 고장"))["changeRequestId"].asLong()

                // when
                val result = propose(refs.b, "eq05", "2026-11-25", "다시")

                // then
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result)).isEqualTo("CHANGE_REQUEST_WAITING: 승인이나 실행을 기다리는 변경안이 있습니다 ($first)")
                assertThat(changeRequestMapper.findChangeRequests(null).map { it.changeRequestId }).containsExactly(first)
            }

            @Test
            fun `미리보기가 받지 않는 자리면 그 오류이고 변경안을 남기지 않으며 시계도 그대로다`() {
                // given: WOC-10
                val refs = changeSeed.고장_난_설비의_작업지시()

                // when
                val result = propose(refs.b, "eq03", "2026-11-24", "eq03 고장")

                // then
                assertThat(client.errorOf(result))
                    .isEqualTo("WORK_ORDER_CHANGE_NOT_ALLOWED: 그 자리로 옮길 수 없습니다 (지금과 같은 설비와 작업일입니다)")
                assertThat(changeRequestMapper.findChangeRequests(null)).isEmpty()
                assertThat(gameClock.status().paused).isFalse()
            }
        }

        private fun propose(
            workOrderNo: String,
            toEquipmentCode: String,
            toWorkDate: String,
            reason: String,
        ) = client.call(
            "propose_work_order_change",
            mapOf("workOrderNo" to workOrderNo, "toEquipmentCode" to toEquipmentCode, "toWorkDate" to toWorkDate, "reason" to reason),
        )
    }

    companion object {
        // 테스트의 지금은 11-23 09:00 이다(FixedClockConfiguration)
        private val TODAY: LocalDate = LocalDate.of(2026, 11, 23)
        private val DAY: LocalDate = WorkOrderChangeSeed.DAY
    }
}
