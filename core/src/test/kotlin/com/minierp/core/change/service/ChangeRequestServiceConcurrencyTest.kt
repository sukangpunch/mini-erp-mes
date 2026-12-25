package com.minierp.core.change.service

import com.minierp.core.auth.domain.AppUser
import com.minierp.core.change.domain.ChangeRequestStatus
import com.minierp.core.change.exception.ChangeRequestErrorCode.CHANGE_REQUEST_NOT_PROPOSED
import com.minierp.core.change.exception.ChangeRequestErrorCode.CHANGE_REQUEST_WAITING
import com.minierp.core.change.fixture.ChangeRequestFixture
import com.minierp.core.change.mapper.ChangeRequestMapper
import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.fixture.GameClockFixture
import com.minierp.core.gameclock.support.GameClock
import com.minierp.core.global.exception.BusinessException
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
import java.time.LocalDateTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * 변경안의 등록과 결정이 동시에 와도 겹치지 않는지 실제 Oracle 에서 본다(APV-02, APV-09).
 * 요청마다 따로 커밋해야 서로를 볼 수 있으므로 롤백으로 감싸지 않고, 끝난 뒤에 넣은 것을 지운다.
 * 실제로 어떻게 맞물릴지는 정할 수 없다. 이 테스트가 보는 것은 "어떻게 맞물려도 결과가 같다"이고,
 * 유일 인덱스에 걸린 뒤 다시 읽는 길과 고친 줄이 없는 길은 ChangeRequestServiceUnitTest 가 늘 같은 방식으로 확인한다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest
class ChangeRequestServiceConcurrencyTest {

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

    private lateinit var refs: WorkOrderChangeRefs
    private lateinit var user: AppUser

    @BeforeEach
    fun `작업지시와 사람을 넣고 공장을 켠다`() {
        refs = changeSeed.고장_난_설비의_작업지시()
        user = mcpCallerFixture.부르는_사람을_넣는다()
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
    @DisplayName("propose - 변경안을 등록한다")
    inner class Propose {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `여러 곳에서 동시에 올려도 변경안은 하나이고 나머지는 CHANGE_REQUEST_WAITING 에 그 번호를 받는다`() {
                // given
                val preview = workOrderChangeService.preview(refs.b, "eq05", WorkOrderChangeSeed.DAY)

                // when
                val outcomes = all { changeRequestService.propose(preview, "eq03 고장", user.userId).changeRequestId }

                // then
                val saved = changeRequestMapper.findChangeRequests(null)
                assertThat(saved).hasSize(1)
                val winnerId = saved.single().changeRequestId
                assertThat(outcomes.filterIsInstance<Long>()).containsExactly(winnerId)
                assertThat(outcomes.filterIsInstance<BusinessException>()).hasSize(SENDERS - 1).allSatisfy {
                    assertThat(it.errorCode).isEqualTo(CHANGE_REQUEST_WAITING)
                    assertThat(it.details).containsExactly("$winnerId")
                }
                assertThat(gameClock.status().paused).isTrue()
            }
        }
    }

    @Nested
    @DisplayName("approve, reject - 변경안을 승인하거나 거절한다")
    inner class Decide {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `승인과 거절이 동시에 와도 하나만 정하고 나머지는 CHANGE_REQUEST_NOT_PROPOSED 를 받는다`() {
                // given
                val proposed = changeRequestService.propose(
                    workOrderChangeService.preview(refs.b, "eq05", WorkOrderChangeSeed.DAY),
                    "eq03 고장",
                    user.userId,
                )

                // when: 반은 승인하고 반은 거절한다
                val outcomes = all { index ->
                    if (index % 2 == 0) {
                        changeRequestService.approve(proposed.changeRequestId, user.userId).status
                    } else {
                        changeRequestService.reject(proposed.changeRequestId, user.userId).status
                    }
                }

                // then: 이긴 하나의 상태가 남는다
                val decided = outcomes.filterIsInstance<ChangeRequestStatus>()
                assertThat(decided).hasSize(1)
                assertThat(changeRequestService.getById(proposed.changeRequestId).status).isEqualTo(decided.single())
                assertThat(outcomes.filterIsInstance<BusinessException>()).hasSize(SENDERS - 1).allSatisfy {
                    assertThat(it.errorCode).isEqualTo(CHANGE_REQUEST_NOT_PROPOSED)
                }
            }
        }
    }

    // 여러 곳에서 같은 순간에 부른다. 돌려받은 값이나 업무 오류를 모은다
    private fun all(call: (Int) -> Any): List<Any> {
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(SENDERS)
        return try {
            (0 until SENDERS)
                .map { index ->
                    pool.submit<Any> {
                        start.await()
                        try {
                            call(index)
                        } catch (e: BusinessException) {
                            e
                        }
                    }
                }
                .also { start.countDown() }
                .map {
                    try {
                        it.get(WAIT_SECONDS, TimeUnit.SECONDS)
                    } catch (e: ExecutionException) {
                        throw e.cause ?: e
                    }
                }
        } finally {
            pool.shutdownNow()
        }
    }

    companion object {
        private const val SENDERS = 8
        private const val WAIT_SECONDS = 30L
        private val GAME_START: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
    }
}
