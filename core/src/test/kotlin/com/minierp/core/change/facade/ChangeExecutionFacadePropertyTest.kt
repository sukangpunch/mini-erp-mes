package com.minierp.core.change.facade

import com.minierp.core.auth.domain.AppUser
import com.minierp.core.change.domain.ChangeRequestStatus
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
import com.minierp.core.mes.workorder.fixture.WorkOrderChangeRefs
import com.minierp.core.mes.workorder.fixture.WorkOrderChangeSeed
import com.minierp.core.mes.workorder.mapper.WorkOrderMapper
import com.minierp.core.mes.workorder.service.WorkOrderChangeService
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.random.Random

/**
 * 승인 준수를 무작위 호출 순서로 실제 Oracle 에서 확인한다(P1~P3, 2026-12-16에 사용자가 정함). 고른 예는 ChangeExecutionFacadeTest 에 있다.
 * 등록, 승인, 거절, 실행을 아무 번호로 아무 순서로, 같은 것을 여러 번 부르고, 사이사이에 자리를 바꾸는 일(끼어드는 작업, 찍기 시작)을 섞는다.
 * 실패하면 kotest 가 그 시드를 알려 준다. 시드를 PropTestConfig(seed = …) 에 넣으면 같은 순서가 다시 나온다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest
class ChangeExecutionFacadePropertyTest {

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

    private lateinit var user: AppUser

    @BeforeEach
    fun `사람을 넣고 공장을 켠다`() {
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
            // JUnit 은 값을 돌려주는 테스트를 조용히 건너뛰므로 Unit 을 돌려주게 못 박는다
            fun `아무 순서로 불러도 작업지시는 실행됨이 된 변경안으로 한 번만 옮겨지고 상태는 정한 화살표로만 움직인다`(): Unit = runBlocking {
                // given: 시드마다 작업지시 B, C, D 를 새로 넣고 호출 순서를 만든다
                val seen = mutableSetOf<ChangeRequestStatus>()

                checkAll(PropTestConfig(iterations = ITERATIONS), Arb.long()) { seed ->
                    changeRequestFixture.변경안을_지운다()
                    masterFixture.계획과_기준정보를_지운다()
                    val refs = changeSeed.고장_난_설비의_작업지시()
                    val random = Random(seed)
                    val ids = mutableListOf<Long>()
                    val executedIds = mutableListOf<Long>()

                    repeat(STEPS) {
                        val placesBefore = placesOf(refs)
                        val statusesBefore = ids.associateWith { changeRequestService.getById(it).status }

                        // when: 한 걸음을 부른다. 업무 오류는 거부된 것이므로 삼키고 성질만 본다
                        val executed = step(random, refs, ids)

                        // then
                        val placesAfter = placesOf(refs)
                        val statusesAfter = ids.associateWith { changeRequestService.getById(it).status }
                        seen += statusesAfter.values

                        // P1: 작업지시의 자리는 실행됨이 된 변경안으로만, 그 변경안의 자리로 바뀐다
                        if (executed == null) {
                            assertThat(placesAfter).describedAs("seed=%d", seed).isEqualTo(placesBefore)
                        } else {
                            val request = changeRequestService.getById(executed)
                            assertThat(placesAfter - refs.b).describedAs("seed=%d", seed).isEqualTo(placesBefore - refs.b)
                            assertThat(placesAfter.getValue(refs.b)).describedAs("seed=%d", seed)
                                .isEqualTo(Place(request.toEquipmentId, request.toWorkDate, request.previewStartAt, request.previewEndAt))
                            executedIds += executed
                        }

                        // P3: 상태는 정한 화살표로만 움직인다
                        statusesBefore.forEach { (id, before) ->
                            assertThat(ALLOWED.getValue(before)).describedAs("seed=%d id=%d", seed, id).contains(statusesAfter.getValue(id))
                        }
                    }

                    // P2: 변경안 하나는 작업지시를 최대 한 번만 바꾼다
                    assertThat(executedIds).describedAs("seed=%d", seed).doesNotHaveDuplicates()
                }

                // 무작위 순서가 실행됨, 실행 실패, 거절됨을 실제로 지나갔다
                assertThat(seen).contains(ChangeRequestStatus.EXECUTED, ChangeRequestStatus.FAILED, ChangeRequestStatus.REJECTED)
            }
        }
    }

    // 걸음 하나를 부르고, 실행됨이 된 변경안이 있으면 그 번호를 돌려준다
    private fun step(
        random: Random,
        refs: WorkOrderChangeRefs,
        ids: MutableList<Long>,
    ): Long? {
        // 대개 마지막에 올린 번호를 고르고, 가끔 앞의 번호나 없는 번호를 고른다. 고르게 뽑으면 실행됨에 거의 닿지 않는다
        val target = if (ids.isNotEmpty() && random.nextInt(4) > 0) ids.last() else (ids + MISSING_ID)[random.nextInt(ids.size + 1)]
        try {
            when (STEP_KINDS[random.nextInt(STEP_KINDS.size)]) {
                0 -> {
                    val (equipmentCode, workDate) = TARGETS[random.nextInt(TARGETS.size)]
                    val preview = workOrderChangeService.preview(refs.b, equipmentCode, workDate)
                    ids += changeRequestService.propose(preview, "eq03 고장", user.userId).changeRequestId
                }
                1 -> changeRequestService.approve(target, user.userId)
                2 -> changeRequestService.reject(target, user.userId)
                3 -> {
                    val result = changeExecutionFacade.execute(target)
                    if (result.changeRequest.status == ChangeRequestStatus.EXECUTED) return target
                }
                // 승인 뒤에 자리를 바꾸는 일. 실행 실패가 나오게 한다
                4 -> changeSeed.사출_작업지시를_더한다(refs, refs.eq05, WorkOrderChangeSeed.DAY.atTime(19, 0), WorkOrderChangeSeed.DAY.atTime(20, 30))
                5 -> changeSeed.진행_중으로_바꾼다(refs.b)
            }
        } catch (_: BusinessException) {
            // 거부된 호출. 아무것도 바뀌지 않았어야 하는 것은 부른 쪽이 본다
        }
        return null
    }

    private fun placesOf(refs: WorkOrderChangeRefs): Map<String, Place> =
        listOf(refs.b, refs.c, refs.d).associateWith { workOrderNo ->
            val workOrder = checkNotNull(workOrderMapper.findByIdForUpdate(checkNotNull(workOrderMapper.findKeyByWorkOrderNo(workOrderNo)).workOrderId))
            Place(workOrder.equipmentId, workOrder.workDate, workOrder.plannedStartAt, workOrder.plannedEndAt)
        }

    // 작업지시가 놓인 자리
    private data class Place(
        val equipmentId: Long,
        val workDate: LocalDate,
        val startAt: LocalDateTime,
        val endAt: LocalDateTime,
    )

    companion object {
        private const val ITERATIONS = 200
        private const val STEPS = 12
        private const val MISSING_ID = 999_999L

        // 걸음의 종류(0 등록, 1 승인, 2 거절, 3 실행, 4 끼어드는 작업, 5 찍기 시작)와 그 비중
        private val STEP_KINDS = listOf(0, 0, 1, 1, 2, 3, 3, 3, 4, 5)
        private val GAME_START: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
        private val TARGETS = listOf("eq05" to WorkOrderChangeSeed.DAY, "eq05" to WorkOrderChangeSeed.NEXT_DAY)
        private val ALLOWED = mapOf(
            ChangeRequestStatus.PROPOSED to setOf(ChangeRequestStatus.PROPOSED, ChangeRequestStatus.APPROVED, ChangeRequestStatus.REJECTED),
            ChangeRequestStatus.APPROVED to setOf(ChangeRequestStatus.APPROVED, ChangeRequestStatus.EXECUTED, ChangeRequestStatus.FAILED),
            ChangeRequestStatus.REJECTED to setOf(ChangeRequestStatus.REJECTED),
            ChangeRequestStatus.EXECUTED to setOf(ChangeRequestStatus.EXECUTED),
            ChangeRequestStatus.FAILED to setOf(ChangeRequestStatus.FAILED),
        )
    }
}
