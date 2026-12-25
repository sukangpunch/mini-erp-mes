package com.minierp.core.change.service

import com.minierp.core.auth.domain.AppUser
import com.minierp.core.change.domain.ChangeRequest
import com.minierp.core.change.domain.ChangeRequestStatus
import com.minierp.core.change.fixture.ChangeRequestFixture
import com.minierp.core.change.mapper.ChangeRequestMapper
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
import org.springframework.context.annotation.Import
import org.springframework.transaction.support.TransactionTemplate
import java.time.LocalDateTime
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * 변경안이 시계를 붙잡고 푸는 것이 커밋에 맞춰 일어나는지 실제 Oracle 에서 본다(APV-10).
 * 서비스를 부르는 쪽의 트랜잭션(TransactionTemplate)으로 커밋 전과 되돌림을 만든다. 롤백으로 감싸지 않고, 끝난 뒤에 넣은 것을 지운다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest
class ChangeRequestServiceTransactionalTest {

    @Autowired
    lateinit var changeRequestService: ChangeRequestService

    @Autowired
    lateinit var workOrderChangeService: WorkOrderChangeService

    @Autowired
    lateinit var changeRequestMapper: ChangeRequestMapper

    @Autowired
    lateinit var gameClock: GameClock

    @Autowired
    lateinit var transactionTemplate: TransactionTemplate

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

    private lateinit var refs: WorkOrderChangeRefs
    private lateinit var user: AppUser

    @BeforeEach
    fun `작업지시와 사람을 넣고 공장을 켠다`() {
        refs = changeSeed.고장_난_설비의_작업지시()
        user = mcpCallerFixture.부르는_사람을_넣는다()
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
    @DisplayName("propose - 변경안을 등록하고 시계를 붙잡는다")
    inner class Propose {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `커밋 전에 다른 스레드가 켠 시계를 커밋한 뒤에 다시 붙잡는다`() {
                // given: 커밋 전에는 다른 스레드(경계의 일)가 변경안을 보지 못해 시계를 다시 켤 수 있다
                val preview = workOrderChangeService.preview(refs.b, "eq05", WorkOrderChangeSeed.DAY)

                // when
                val resumedBeforeCommit = transactionTemplate.execute {
                    changeRequestService.propose(preview, "eq03 고장", user.userId)
                    inOtherThread { gameClock.resumeIfFree() }
                    !gameClock.status().paused
                }

                // then
                assertThat(resumedBeforeCommit).isTrue()
                assertThat(changeRequestService.findPending()).isNotNull()
                assertThat(gameClock.status().paused).isTrue()
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `등록이 되돌아가면 변경안은 남지 않고 커밋 뒤의 붙잡기도 돌지 않는다`() {
                // given
                val preview = workOrderChangeService.preview(refs.b, "eq05", WorkOrderChangeSeed.DAY)

                // when
                transactionTemplate.executeWithoutResult { status ->
                    changeRequestService.propose(preview, "eq03 고장", user.userId)
                    status.setRollbackOnly()
                }

                // then: 안에서 붙잡은 시계는 멈춘 채다. 붙잡는 변경안이 없으니 사람이 켤 수 있다
                assertThat(changeRequestMapper.findChangeRequests(null)).isEmpty()
                assertThat(gameClock.status().paused).isTrue()
                assertThat(gameClock.start().paused).isFalse()
            }
        }
    }

    @Nested
    @DisplayName("reject - 변경안을 거절하고 시계를 풀어 본다")
    inner class Reject {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `거절이 커밋되기 전에는 시계를 켜지 않고 커밋한 뒤에 켠다`() {
                // given
                val proposed = propose()

                // when
                val pausedBeforeCommit = transactionTemplate.execute {
                    changeRequestService.reject(proposed.changeRequestId, user.userId)
                    gameClock.status().paused
                }

                // then
                assertThat(pausedBeforeCommit).isTrue()
                assertThat(gameClock.status().paused).isFalse()
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `거절이 되돌아가면 변경안은 등록됨이고 시계는 멈춘 채다`() {
                // given
                val proposed = propose()

                // when
                transactionTemplate.executeWithoutResult { status ->
                    changeRequestService.reject(proposed.changeRequestId, user.userId)
                    status.setRollbackOnly()
                }

                // then
                assertThat(changeRequestService.getById(proposed.changeRequestId).status).isEqualTo(ChangeRequestStatus.PROPOSED)
                assertThat(gameClock.status().paused).isTrue()
            }
        }
    }

    private fun propose(): ChangeRequest =
        changeRequestService.propose(workOrderChangeService.preview(refs.b, "eq05", WorkOrderChangeSeed.DAY), "eq03 고장", user.userId)

    // 다른 스레드는 다른 연결을 쓰므로 커밋하지 않은 줄을 보지 못한다
    private fun inOtherThread(work: () -> Unit) {
        val pool = Executors.newSingleThreadExecutor()
        try {
            pool.submit(work).get(WAIT_SECONDS, TimeUnit.SECONDS)
        } finally {
            pool.shutdownNow()
        }
    }

    companion object {
        private val GAME_START: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
        private const val WAIT_SECONDS = 30L
    }
}
