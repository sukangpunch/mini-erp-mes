package com.minierp.core.change.controller

import com.minierp.core.auth.domain.AppUser
import com.minierp.core.auth.infrastructure.AccessTokenIssuer
import com.minierp.core.change.domain.ChangeRequest
import com.minierp.core.change.domain.ChangeRequestStatus
import com.minierp.core.change.fixture.ChangeRequestFixture
import com.minierp.core.change.mapper.ChangeRequestMapper
import com.minierp.core.change.service.ChangeRequestService
import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.fixture.GameClockFixture
import com.minierp.core.gameclock.support.GameClock
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mcp.fixture.McpCallerFixture
import com.minierp.core.mes.workorder.fixture.WorkOrderChangeRefs
import com.minierp.core.mes.workorder.fixture.WorkOrderChangeSeed
import com.minierp.core.mes.workorder.service.WorkOrderChangeService
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.test.web.servlet.assertj.MockMvcTester
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 사람이 변경안을 보고 승인하거나 거절한다(APV-01, APV-02, APV-05). 기다리는 변경안은 게임 시계를 붙잡는다(APV-10).
 * 시계는 바꿀 때마다 따로 커밋하므로 준비 데이터도 실제로 커밋하고 끝난 뒤 지운다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest
@AutoConfigureMockMvc
class ChangeRequestControllerTest {

    @Autowired
    lateinit var mvc: MockMvcTester

    @Autowired
    lateinit var changeRequestService: ChangeRequestService

    @Autowired
    lateinit var workOrderChangeService: WorkOrderChangeService

    @Autowired
    lateinit var changeRequestMapper: ChangeRequestMapper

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
    lateinit var accessTokenIssuer: AccessTokenIssuer

    private lateinit var refs: WorkOrderChangeRefs
    private lateinit var user: AppUser
    private lateinit var token: String

    @BeforeEach
    fun `작업지시와 사람을 넣고 공장을 켠다`() {
        refs = changeSeed.고장_난_설비의_작업지시()
        user = mcpCallerFixture.부르는_사람을_넣는다()
        token = accessTokenIssuer.issue(user).accessToken
        // 시계를 끈 환경이라 처음 물을 때 읽을 줄을 둔다. 앞의 테스트가 남긴 상태와 상관없이 흐르는 공장에서 시작한다
        gameClockFixture.시계(ClockChangeType.START, LocalDateTime.now(), GAME_START, 60)
        gameClock.start()
    }

    @AfterEach
    fun `넣은 것을 지운다`() {
        changeRequestFixture.변경안을_지운다()
        mcpCallerFixture.부르는_사람과_호출_기록을_지운다(user.userId)
        masterFixture.계획과_기준정보를_지운다()
        gameClockFixture.시계를_지운다()
    }

    @Nested
    @DisplayName("GET /api/change-requests - 변경안을 최근에 올린 것부터 본다")
    inner class GetAll {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `올린 변경안을 상태와 까닭과 승인 때 보여 줄 미리보기와 함께 돌려준다`() {
                // given
                val proposed = propose()

                // when
                val result = mvc.get().uri("/api/change-requests").header(HttpHeaders.AUTHORIZATION, "Bearer $token").exchange()

                // then
                assertThat(result).hasStatusOk()
                assertThat(result).bodyJson().extractingPath("$[0].changeRequestId").isEqualTo(proposed.changeRequestId.toInt())
                assertThat(result).bodyJson().extractingPath("$[0].status").isEqualTo("PROPOSED")
                assertThat(result).bodyJson().extractingPath("$[0].reason").isEqualTo("eq03 고장")
                assertThat(result).bodyJson().extractingPath("$[0].preview.workOrderNo").isEqualTo(refs.b)
                assertThat(result).bodyJson().extractingPath("$[0].preview.to.equipmentCode").isEqualTo("eq05")
                assertThat(result).bodyJson().extractingPath("$[0].preview.to.startAt").isEqualTo("2026-11-24T19:00:00")
            }

            @Test
            fun `상태를 주면 그 상태의 것만 돌려준다`() {
                // given
                propose()

                // when
                val result = mvc.get().uri("/api/change-requests?status=REJECTED").header(HttpHeaders.AUTHORIZATION, "Bearer $token").exchange()

                // then
                assertThat(result).hasStatusOk()
                assertThat(result).bodyJson().extractingPath("$.length()").isEqualTo(0)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `JWT 없이 부르면 401 이다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertThat(mvc.get().uri("/api/change-requests").exchange()).hasStatus(HttpStatus.UNAUTHORIZED)
            }
        }
    }

    @Nested
    @DisplayName("GET /api/change-requests/{id} - 변경안 하나를 본다")
    inner class GetById {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `번호로 그 변경안을 돌려준다`() {
                // given
                val proposed = propose()

                // when
                val result = mvc.get().uri("/api/change-requests/{id}", proposed.changeRequestId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer $token").exchange()

                // then
                assertThat(result).hasStatusOk()
                assertThat(result).bodyJson().extractingPath("$.proposedBy").isEqualTo(user.userId.toInt())
                assertThat(result).bodyJson().extractingPath("$.proposedAt").isEqualTo("2026-11-23T09:00:00")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 번호면 404 와 그 번호를 돌려준다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = mvc.get().uri("/api/change-requests/{id}", -1).header(HttpHeaders.AUTHORIZATION, "Bearer $token").exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.NOT_FOUND)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("CHANGE_REQUEST_NOT_FOUND")
                assertThat(result).bodyJson().extractingPath("$.details[0]").isEqualTo("-1")
            }
        }
    }

    @Nested
    @DisplayName("POST /api/change-requests/{id}/approve - 변경안을 승인한다")
    inner class Approve {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `올린 사람도 승인할 수 있고 승인됨이 되며 실행될 때까지 시계는 멈춘 채다`() {
                // given: APV-05, APV-04
                val proposed = propose()

                // when
                val result = decide(proposed.changeRequestId, "approve")

                // then
                assertThat(result).hasStatusOk()
                assertThat(result).bodyJson().extractingPath("$.status").isEqualTo("APPROVED")
                assertThat(result).bodyJson().extractingPath("$.decidedBy").isEqualTo(user.userId.toInt())
                val saved = checkNotNull(changeRequestMapper.findChangeRequest(proposed.changeRequestId))
                assertThat(saved.status).isEqualTo(ChangeRequestStatus.APPROVED)
                assertThat(saved.decidedAt).isEqualTo(FixedClockConfiguration.NOW)
                assertThat(gameClock.status().paused).isTrue()
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `거절된 변경안을 승인하면 409 와 그 상태를 돌려주고 바꾸지 않는다`() {
                // given: APV-02-1
                val proposed = propose()
                changeRequestService.reject(proposed.changeRequestId, user.userId)

                // when
                val result = decide(proposed.changeRequestId, "approve")

                // then
                assertThat(result).hasStatus(HttpStatus.CONFLICT)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("CHANGE_REQUEST_NOT_PROPOSED")
                assertThat(result).bodyJson().extractingPath("$.details[0]").isEqualTo("${proposed.changeRequestId}: REJECTED")
                assertThat(changeRequestMapper.findChangeRequest(proposed.changeRequestId)?.status).isEqualTo(ChangeRequestStatus.REJECTED)
            }

            @Test
            fun `없는 번호면 404 다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = decide(-1, "approve")

                // then
                assertThat(result).hasStatus(HttpStatus.NOT_FOUND)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("CHANGE_REQUEST_NOT_FOUND")
            }

            @Test
            fun `JWT 없이 부르면 401 이고 바꾸지 않는다`() {
                // given
                val proposed = propose()

                // when
                val result = mvc.post().uri("/api/change-requests/{id}/approve", proposed.changeRequestId).exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED)
                assertThat(changeRequestMapper.findChangeRequest(proposed.changeRequestId)?.status).isEqualTo(ChangeRequestStatus.PROPOSED)
            }
        }
    }

    @Nested
    @DisplayName("POST /api/change-requests/{id}/reject - 변경안을 거절한다")
    inner class Reject {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `거절됨이 되고 올릴 때 멈춘 시계가 그 시각부터 다시 간다`() {
                // given: APV-10-1
                val proposed = propose()
                val heldAt = gameClock.status()

                // when
                val result = decide(proposed.changeRequestId, "reject")

                // then
                assertThat(result).hasStatusOk()
                assertThat(result).bodyJson().extractingPath("$.status").isEqualTo("REJECTED")
                assertThat(heldAt.paused).isTrue()
                assertThat(gameClock.status().paused).isFalse()
                assertThat(gameClock.status().gameTime).isAfterOrEqualTo(heldAt.gameTime)
            }

            @Test
            fun `사람이 멈춰 둔 공장은 거절해도 멈춘 채다`() {
                // given: APV-10-4
                gameClock.stop()
                val proposed = propose()

                // when
                val result = decide(proposed.changeRequestId, "reject")

                // then
                assertThat(result).hasStatusOk()
                assertThat(gameClock.status().paused).isTrue()
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `승인된 변경안을 거절하면 409 이고 시계는 멈춘 채다`() {
                // given: 승인한 것은 실행으로만 끝난다(APV-04)
                val proposed = propose()
                changeRequestService.approve(proposed.changeRequestId, user.userId)

                // when
                val result = decide(proposed.changeRequestId, "reject")

                // then
                assertThat(result).hasStatus(HttpStatus.CONFLICT)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("CHANGE_REQUEST_NOT_PROPOSED")
                assertThat(gameClock.status().paused).isTrue()
            }
        }
    }

    @Nested
    @DisplayName("POST /api/game-clock/start - 기다리는 변경안이 있으면 공장을 켜지 못한다")
    inner class StartWhileWaiting {

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `기다리는 변경안이 있으면 409 와 그 번호를 돌려주고 시계는 멈춘 채다`() {
                // given: APV-10-2
                val proposed = propose()

                // when
                val result = mvc.post().uri("/api/game-clock/start").exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.CONFLICT)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("CHANGE_REQUEST_WAITING")
                assertThat(result).bodyJson().extractingPath("$.details[0]").isEqualTo("${proposed.changeRequestId}")
                assertThat(gameClock.status().paused).isTrue()
            }
        }
    }

    // 에이전트가 올리는 것과 같은 길(미리보기를 다시 계산해 등록)로 올린다
    private fun propose(): ChangeRequest =
        changeRequestService.propose(workOrderChangeService.preview(refs.b, "eq05", DAY), "eq03 고장", user.userId)

    private fun decide(
        changeRequestId: Long,
        action: String,
    ) = mvc.post().uri("/api/change-requests/{id}/{action}", changeRequestId, action)
        .header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        .exchange()

    companion object {
        private val DAY: LocalDate = LocalDate.of(2026, 11, 24)
        private val GAME_START: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
    }
}
