package com.minierp.core.mcp.change.tool

import com.minierp.core.auth.domain.AppUser
import com.minierp.core.auth.infrastructure.AccessTokenIssuer
import com.minierp.core.change.domain.ChangeRequest
import com.minierp.core.change.domain.ChangeRequestStatus
import com.minierp.core.change.fixture.ChangeRequestFixture
import com.minierp.core.change.mapper.ChangeRequestMapper
import com.minierp.core.change.service.ChangeRequestService
import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.McpTestClient
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.fixture.GameClockFixture
import com.minierp.core.gameclock.support.GameClock
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mcp.calllog.domain.McpCallLog
import com.minierp.core.mcp.calllog.mapper.McpCallLogMapper
import com.minierp.core.mcp.fixture.McpCallerFixture
import com.minierp.core.mes.workorder.domain.WorkOrder
import com.minierp.core.mes.workorder.fixture.WorkOrderChangeRefs
import com.minierp.core.mes.workorder.fixture.WorkOrderChangeSeed
import com.minierp.core.mes.workorder.mapper.WorkOrderMapper
import com.minierp.core.mes.workorder.service.WorkOrderChangeService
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
 * MCP 클라이언트로 실제 포트의 /mcp 에 붙어 승인된 변경안을 실행한다(APV-01, APV-03, APV-06, APV-11).
 * 서버는 다른 트랜잭션에서 읽으므로 준비 데이터를 실제로 커밋하고 끝난 뒤 지운다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ChangeToolsTest {

    @Autowired
    lateinit var changeRequestService: ChangeRequestService

    @Autowired
    lateinit var workOrderChangeService: WorkOrderChangeService

    @Autowired
    lateinit var changeRequestMapper: ChangeRequestMapper

    @Autowired
    lateinit var workOrderMapper: WorkOrderMapper

    @Autowired
    lateinit var mcpCallLogMapper: McpCallLogMapper

    @Autowired
    lateinit var gameClock: GameClock

    @Autowired
    lateinit var changeSeed: WorkOrderChangeSeed

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var gameClockFixture: GameClockFixture

    @Autowired
    lateinit var changeRequestFixture: ChangeRequestFixture

    @Autowired
    lateinit var mcpCallerFixture: McpCallerFixture

    @Autowired
    lateinit var jsonMapper: JsonMapper

    @Autowired
    lateinit var accessTokenIssuer: AccessTokenIssuer

    @LocalServerPort
    var port: Int = 0

    private lateinit var client: McpTestClient
    private lateinit var refs: WorkOrderChangeRefs

    // 변경안을 올리고 승인한 사람. 에이전트(client)와 따로 둔다
    private lateinit var approver: AppUser

    @BeforeEach
    fun `작업지시와 사람을 넣고 공장을 켠다`() {
        client = McpTestClient(port, jsonMapper, accessTokenIssuer, mcpCallerFixture)
        approver = mcpCallerFixture.부르는_사람을_넣는다()
        refs = changeSeed.고장_난_설비의_작업지시()
        // 시계를 끈 환경이라 처음 물을 때 읽을 줄을 둔다. 앞의 테스트가 남긴 상태와 상관없이 흐르는 공장에서 시작한다
        gameClockFixture.시계(ClockChangeType.START, LocalDateTime.now(), GAME_START, 60)
        gameClock.start()
    }

    @AfterEach
    fun `붙은 것을 끊고 넣은 것을 지운다`() {
        client.close()
        changeRequestFixture.변경안을_지운다()
        mcpCallerFixture.부르는_사람과_호출_기록을_지운다(approver.userId)
        masterFixture.계획과_기준정보를_지운다()
        gameClockFixture.시계를_지운다()
    }

    @Nested
    @DisplayName("execute_change - 승인된 변경안을 실행한다")
    inner class ExecuteChange {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `승인된 변경안을 실행하면 작업지시가 옮겨지고 실행됨이 되며 시계가 다시 간다`() {
                // given: APV-01-1. WOC-02-1 의 B 를 eq05 로 옮기는 변경안이 승인됐다
                val approved = approve(propose())

                // when
                val result = execute(approved.changeRequestId)

                // then: B 는 eq05 의 19:00 ~ 23:10 이고 그날 eq05 의 C 다음 순번이다
                assertThat(result.isError()).isNotEqualTo(true)
                val body = client.bodyOf(result)
                assertThat(body["changeRequestId"].asLong()).isEqualTo(approved.changeRequestId)
                assertThat(body["status"].asString()).isEqualTo("EXECUTED")
                assertThat(body["to"]["equipmentCode"].asString()).isEqualTo("eq05")
                val moved = workOrderOf(refs.b)
                assertThat(moved.equipmentId).isEqualTo(refs.eq05)
                assertThat(moved.workDate).isEqualTo(WorkOrderChangeSeed.DAY)
                assertThat(moved.plannedStartAt).isEqualTo(WorkOrderChangeSeed.DAY.atTime(19, 0))
                assertThat(moved.plannedEndAt).isEqualTo(WorkOrderChangeSeed.DAY.atTime(23, 10))
                assertThat(moved.seqNo).isEqualTo(workOrderOf(refs.c).seqNo + 1)
                val saved = changeRequestService.getById(approved.changeRequestId)
                assertThat(saved.status).isEqualTo(ChangeRequestStatus.EXECUTED)
                assertThat(saved.executedAt).isNotNull()
                assertThat(gameClock.status().paused).isFalse()
            }

            @Test
            fun `실행이 성공하면 호출 기록에 OK 와 변경안 번호가 남는다`() {
                // given
                val approved = approve(propose())

                // when
                execute(approved.changeRequestId)

                // then
                val log = myLogs().single()
                assertThat(log.toolName).isEqualTo("execute_change")
                assertThat(log.resultCode).isEqualTo("OK")
                assertThat(log.changeRequestId).isEqualTo(approved.changeRequestId)
            }

            @Test
            fun `목록에서 실행 도구는 바꾼다고 보이고 변경안 번호를 꼭 받는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val tool = client.tool("execute_change")

                // then
                assertThat(tool.annotations().readOnlyHint()).isFalse()
                assertThat(tool.inputSchema()["required"] as List<*>).containsExactly("changeRequestId")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `승인 뒤 옮겨 갈 자리가 바뀌었으면 CHANGE_REQUEST_FAILED 와 까닭을 돌려주고 실행 실패로 남기며 시계가 다시 간다`() {
                // given: APV-03-1. 승인한 뒤 eq05 의 C 뒤에 19:00 ~ 20:30 작업이 끼어들었다
                val approved = approve(propose())
                changeSeed.사출_작업지시를_더한다(refs, refs.eq05, WorkOrderChangeSeed.DAY.atTime(19, 0), WorkOrderChangeSeed.DAY.atTime(20, 30))
                val before = workOrderOf(refs.b)

                // when
                val result = execute(approved.changeRequestId)

                // then: 작업지시는 그대로다. 실패한 상태와 호출 기록은 함께 커밋된다(APV-11)
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result)).isEqualTo(
                    "CHANGE_REQUEST_FAILED: 변경안을 실행하지 못했습니다 " +
                        "(${approved.changeRequestId}, 승인 때와 자리가 다릅니다: " +
                        "eq05 2026-11-24T19:00 ~ 2026-11-24T23:10 → eq05 2026-11-24T20:30 ~ 2026-11-25T00:40)",
                )
                assertThat(workOrderOf(refs.b)).isEqualTo(before)
                val saved = changeRequestService.getById(approved.changeRequestId)
                assertThat(saved.status).isEqualTo(ChangeRequestStatus.FAILED)
                assertThat(saved.failureReason).isEqualTo(
                    "승인 때와 자리가 다릅니다: eq05 2026-11-24T19:00 ~ 2026-11-24T23:10 → eq05 2026-11-24T20:30 ~ 2026-11-25T00:40",
                )
                assertThat(saved.executedAt).isNotNull()
                val log = myLogs().single()
                assertThat(log.resultCode).isEqualTo("CHANGE_REQUEST_FAILED")
                assertThat(log.changeRequestId).isEqualTo(approved.changeRequestId)
                assertThat(gameClock.status().paused).isFalse()
            }

            @Test
            fun `승인되지 않은 변경안은 CHANGE_REQUEST_NOT_APPROVED 이고 작업지시와 변경안과 시계가 그대로다`() {
                // given: APV-06-1
                val proposed = propose()
                val before = workOrderOf(refs.b)

                // when
                val result = execute(proposed.changeRequestId)

                // then
                assertThat(client.errorOf(result))
                    .isEqualTo("CHANGE_REQUEST_NOT_APPROVED: 승인된 변경안만 실행합니다 (${proposed.changeRequestId}: PROPOSED)")
                assertThat(workOrderOf(refs.b)).isEqualTo(before)
                assertThat(changeRequestService.getById(proposed.changeRequestId).status).isEqualTo(ChangeRequestStatus.PROPOSED)
                assertThat(gameClock.status().paused).isTrue()
                assertThat(myLogs().single().resultCode).isEqualTo("CHANGE_REQUEST_NOT_APPROVED")
            }

            @Test
            fun `이미 실행한 변경안은 CHANGE_REQUEST_ALREADY_EXECUTED 이고 작업지시를 다시 옮기지 않는다`() {
                // given: APV-06-2
                val approved = approve(propose())
                execute(approved.changeRequestId)
                val executed = workOrderOf(refs.b)

                // when
                val result = execute(approved.changeRequestId)

                // then
                assertThat(client.errorOf(result))
                    .isEqualTo("CHANGE_REQUEST_ALREADY_EXECUTED: 이미 실행한 변경안입니다 (${approved.changeRequestId})")
                assertThat(workOrderOf(refs.b)).isEqualTo(executed)
            }

            @Test
            fun `거절된 변경안과 없는 번호는 각각 NOT_APPROVED 와 NOT_FOUND 이고 없는 번호는 기록에 변경안을 잇지 않는다`() {
                // given
                val rejected = changeRequestService.reject(propose().changeRequestId, approver.userId)

                // when
                val rejectedResult = execute(rejected.changeRequestId)
                val missingResult = execute(NO_SUCH_CHANGE_REQUEST)

                // then
                assertThat(client.errorOf(rejectedResult))
                    .isEqualTo("CHANGE_REQUEST_NOT_APPROVED: 승인된 변경안만 실행합니다 (${rejected.changeRequestId}: REJECTED)")
                assertThat(client.errorOf(missingResult))
                    .isEqualTo("CHANGE_REQUEST_NOT_FOUND: 변경안을 찾을 수 없습니다 ($NO_SUCH_CHANGE_REQUEST)")
                assertThat(myLogs().map { it.changeRequestId }).containsOnlyNulls()
            }

            @Test
            fun `호출 기록을 남기지 못하면 INTERNAL_ERROR 이고 작업지시도 변경안도 실행하기 전으로 되돌아간다`() {
                // given: 부르는 사람의 줄을 지워 기록의 외래키가 거부한다. 변경 도구는 실행과 기록을 함께 커밋한다(2026-12-25에 사용자가 정함)
                val approved = approve(propose())
                val before = workOrderOf(refs.b)
                mcpCallerFixture.부르는_사람과_호출_기록을_지운다(client.userId)

                // when
                val result = execute(approved.changeRequestId)

                // then
                assertThat(client.errorOf(result)).isEqualTo("INTERNAL_ERROR: 요청을 처리하지 못했습니다")
                assertThat(workOrderOf(refs.b)).isEqualTo(before)
                assertThat(changeRequestService.getById(approved.changeRequestId).status).isEqualTo(ChangeRequestStatus.APPROVED)
                assertThat(gameClock.status().paused).isTrue()
            }
        }
    }

    private fun propose(): ChangeRequest =
        changeRequestService.propose(workOrderChangeService.preview(refs.b, "eq05", WorkOrderChangeSeed.DAY), "eq03 고장", approver.userId)

    private fun approve(proposed: ChangeRequest): ChangeRequest = changeRequestService.approve(proposed.changeRequestId, approver.userId)

    private fun execute(changeRequestId: Long) = client.call("execute_change", mapOf("changeRequestId" to changeRequestId))

    private fun workOrderOf(workOrderNo: String): WorkOrder =
        checkNotNull(workOrderMapper.findByIdForUpdate(checkNotNull(workOrderMapper.findKeyByWorkOrderNo(workOrderNo)).workOrderId))

    private fun myLogs(): List<McpCallLog> =
        mcpCallLogMapper.findMcpCallLogs(GAME_START.minusDays(1), GAME_START.plusDays(1), "execute_change", 0, 100)
            .filter { it.userId == client.userId }

    companion object {
        private val GAME_START: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
        private const val NO_SUCH_CHANGE_REQUEST = 999_999L
    }
}
