package com.minierp.core.change.facade

import com.minierp.core.auth.domain.AppUser
import com.minierp.core.change.domain.ChangeRequest
import com.minierp.core.change.domain.ChangeRequestStatus
import com.minierp.core.change.exception.ChangeRequestErrorCode.CHANGE_REQUEST_NOT_APPROVED
import com.minierp.core.change.fixture.ChangeRequestFixture
import com.minierp.core.change.service.ChangeRequestService
import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.fixture.GameClockFixture
import com.minierp.core.gameclock.support.GameClock
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mcp.fixture.McpCallerFixture
import com.minierp.core.mes.workorder.domain.WorkOrder
import com.minierp.core.mes.workorder.fixture.WorkOrderChangeRefs
import com.minierp.core.mes.workorder.fixture.WorkOrderChangeSeed
import com.minierp.core.mes.workorder.mapper.WorkOrderMapper
import com.minierp.core.mes.workorder.service.WorkOrderChangeService
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import java.time.LocalDateTime

/**
 * 승인된 변경안의 실행을 실제 Oracle 에서 돌린다(APV-01, APV-03, APV-06). 도구가 아닌 길로 부를 때도 같은 결과여야 한다.
 * 실행 실패도 커밋돼야 하므로 롤백으로 감싸지 않고, 끝난 뒤에 넣은 것을 지운다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest
class ChangeExecutionFacadeTest {

    @Autowired
    lateinit var changeExecutionFacade: ChangeExecutionFacade

    @Autowired
    lateinit var changeRequestService: ChangeRequestService

    @Autowired
    lateinit var workOrderChangeService: WorkOrderChangeService

    @Autowired
    lateinit var workOrderMapper: WorkOrderMapper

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
    @DisplayName("execute - 승인된 변경안을 실행한다")
    inner class Execute {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `승인 때와 같으면 작업지시를 옮기고 실행됨으로 남기며 시계가 다시 간다`() {
                // given: APV-01-1
                val approved = approve(propose())

                // when
                val result = changeExecutionFacade.execute(approved.changeRequestId)

                // then
                assertThat(result.changeRequest.status).isEqualTo(ChangeRequestStatus.EXECUTED)
                assertThat(changeRequestService.getById(approved.changeRequestId).status).isEqualTo(ChangeRequestStatus.EXECUTED)
                val moved = workOrderOf(refs.b)
                assertThat(moved.equipmentId).isEqualTo(refs.eq05)
                assertThat(moved.plannedStartAt).isEqualTo(WorkOrderChangeSeed.DAY.atTime(19, 0))
                assertThat(gameClock.status().paused).isFalse()
            }

            @Test
            fun `승인 뒤 작업지시를 찍기 시작했으면 옮기지 않고 그 오류의 글로 실행 실패를 남긴다`() {
                // given: 미리보기가 오류를 내도 실행 실패는 커밋된다
                val approved = approve(propose())
                changeSeed.진행_중으로_바꾼다(refs.b)
                val before = workOrderOf(refs.b)

                // when
                val result = changeExecutionFacade.execute(approved.changeRequestId)

                // then
                assertThat(result.changeRequest.status).isEqualTo(ChangeRequestStatus.FAILED)
                val saved = changeRequestService.getById(approved.changeRequestId)
                assertThat(saved.status).isEqualTo(ChangeRequestStatus.FAILED)
                assertThat(saved.failureReason).isEqualTo("WORK_ORDER_NOT_CHANGEABLE: 시작하지 않은 작업지시만 바꿀 수 있습니다 (${refs.b}: RUNNING)")
                assertThat(workOrderOf(refs.b)).isEqualTo(before)
                assertThat(gameClock.status().paused).isFalse()
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `승인되지 않은 변경안이면 CHANGE_REQUEST_NOT_APPROVED 이고 아무것도 바꾸지 않는다`() {
                // given: APV-06-1
                val proposed = propose()
                val before = workOrderOf(refs.b)

                // when & then
                assertThatThrownBy { changeExecutionFacade.execute(proposed.changeRequestId) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(CHANGE_REQUEST_NOT_APPROVED)
                assertThat(workOrderOf(refs.b)).isEqualTo(before)
                assertThat(changeRequestService.getById(proposed.changeRequestId).status).isEqualTo(ChangeRequestStatus.PROPOSED)
            }
        }
    }

    private fun propose(): ChangeRequest =
        changeRequestService.propose(workOrderChangeService.preview(refs.b, "eq05", WorkOrderChangeSeed.DAY), "eq03 고장", user.userId)

    private fun approve(proposed: ChangeRequest): ChangeRequest = changeRequestService.approve(proposed.changeRequestId, user.userId)

    private fun workOrderOf(workOrderNo: String): WorkOrder =
        checkNotNull(workOrderMapper.findByIdForUpdate(checkNotNull(workOrderMapper.findKeyByWorkOrderNo(workOrderNo)).workOrderId))

    companion object {
        private val GAME_START: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
    }
}
