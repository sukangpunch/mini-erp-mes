package com.minierp.core.change.mapper

import com.minierp.core.auth.domain.AppUser
import com.minierp.core.auth.mapper.AppUserMapper
import com.minierp.core.change.domain.ChangeRequest
import com.minierp.core.change.domain.ChangeRequestStatus
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.mes.workorder.fixture.WorkOrderChangeRefs
import com.minierp.core.mes.workorder.fixture.WorkOrderChangeSeed
import com.minierp.core.mes.workorder.mapper.WorkOrderMapper
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DuplicateKeyException
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.LocalDateTime

/** 변경안 매퍼의 SQL 을 실제 Oracle 에서 확인한다. 넣은 줄은 테스트가 끝날 때 되돌아간다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class ChangeRequestMapperTest {

    @Autowired
    lateinit var changeRequestMapper: ChangeRequestMapper

    @Autowired
    lateinit var changeSeed: WorkOrderChangeSeed

    @Autowired
    lateinit var workOrderMapper: WorkOrderMapper

    @Autowired
    lateinit var appUserMapper: AppUserMapper

    private lateinit var refs: WorkOrderChangeRefs
    private var workOrderId = 0L
    private var userId = 0L

    @BeforeEach
    fun `옮길 작업지시와 올리는 사람을 넣는다`() {
        refs = changeSeed.고장_난_설비의_작업지시()
        workOrderId = checkNotNull(workOrderMapper.findKeyByWorkOrderNo(refs.b)).workOrderId
        userId = appUserMapper.findNextAppUserId()
        appUserMapper.insertAppUser(AppUser(userId, "proposer-$userId", NO_PASSWORD, "올리는 사람"))
    }

    @Nested
    @DisplayName("insertChangeRequest, findChangeRequest - 변경안을 넣고 번호로 읽는다")
    inner class InsertAndFind {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `넣은 줄을 읽으면 같은 내용이고 미리보기 JSON 과 1000분의 1초가 남는다`() {
                // given
                val changeRequest = proposed(proposedAt = LocalDateTime.of(2026, 11, 23, 9, 0, 0, 123_000_000))

                // when
                changeRequestMapper.insertChangeRequest(changeRequest)

                // then
                assertThat(changeRequestMapper.findChangeRequest(changeRequest.changeRequestId)).isEqualTo(changeRequest)
            }

            @Test
            fun `없는 번호면 null 이다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertThat(changeRequestMapper.findChangeRequest(-1)).isNull()
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `기다리는 변경안이 있는데 하나 더 넣으면 유일 인덱스가 막는다`() {
                // given: APV-09
                changeRequestMapper.insertChangeRequest(proposed())

                // when & then
                assertThatThrownBy { changeRequestMapper.insertChangeRequest(proposed()) }
                    .isInstanceOf(DuplicateKeyException::class.java)
            }
        }
    }

    @Nested
    @DisplayName("findPendingChangeRequest - 기다리는 변경안을 읽는다")
    inner class FindPendingChangeRequest {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `승인됨도 실행될 때까지 기다리는 것이다`() {
                // given: 거절된 것 하나와 승인된 것 하나
                val rejected = proposed()
                changeRequestMapper.insertChangeRequest(rejected)
                changeRequestMapper.updateDecision(rejected.changeRequestId, ChangeRequestStatus.REJECTED, userId, NOW)
                val approved = proposed()
                changeRequestMapper.insertChangeRequest(approved)
                changeRequestMapper.updateDecision(approved.changeRequestId, ChangeRequestStatus.APPROVED, userId, NOW)

                // when & then
                assertThat(changeRequestMapper.findPendingChangeRequest()?.changeRequestId).isEqualTo(approved.changeRequestId)
            }

            @Test
            fun `끝난 것뿐이면 null 이다`() {
                // given
                val rejected = proposed()
                changeRequestMapper.insertChangeRequest(rejected)
                changeRequestMapper.updateDecision(rejected.changeRequestId, ChangeRequestStatus.REJECTED, userId, NOW)

                // when & then
                assertThat(changeRequestMapper.findPendingChangeRequest()).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findChangeRequests - 변경안을 최근에 올린 것부터 읽는다")
    inner class FindChangeRequests {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `상태를 주지 않으면 모두를 번호가 큰 것부터 읽고 주면 그 상태만 읽는다`() {
                // given
                val first = proposed()
                changeRequestMapper.insertChangeRequest(first)
                changeRequestMapper.updateDecision(first.changeRequestId, ChangeRequestStatus.REJECTED, userId, NOW)
                val second = proposed()
                changeRequestMapper.insertChangeRequest(second)

                // when
                val all = changeRequestMapper.findChangeRequests(null)
                val rejected = changeRequestMapper.findChangeRequests(ChangeRequestStatus.REJECTED)

                // then: 다른 테스트가 커밋한 줄이 있을 수 있어 넣은 것만 본다
                val mine = setOf(first.changeRequestId, second.changeRequestId)
                assertThat(all.map { it.changeRequestId }.filter { it in mine }).containsExactly(second.changeRequestId, first.changeRequestId)
                assertThat(rejected.map { it.changeRequestId }).contains(first.changeRequestId).doesNotContain(second.changeRequestId)
            }
        }
    }

    @Nested
    @DisplayName("updateDecision - 등록됨인 변경안만 승인이나 거절로 고친다")
    inner class UpdateDecision {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `등록됨이면 상태와 정한 사람과 시각을 고치고 한 줄이라고 돌려준다`() {
                // given
                val changeRequest = proposed()
                changeRequestMapper.insertChangeRequest(changeRequest)

                // when
                val updated = changeRequestMapper.updateDecision(changeRequest.changeRequestId, ChangeRequestStatus.APPROVED, userId, NOW)

                // then
                assertThat(updated).isEqualTo(1)
                assertThat(changeRequestMapper.findChangeRequest(changeRequest.changeRequestId))
                    .isEqualTo(changeRequest.copy(status = ChangeRequestStatus.APPROVED, decidedBy = userId, decidedAt = NOW))
            }

            @Test
            fun `이미 정한 것이면 고치지 않고 0 줄이라고 돌려준다`() {
                // given: 두 곳에서 동시에 눌러 앞의 것이 먼저 거절했다
                val changeRequest = proposed()
                changeRequestMapper.insertChangeRequest(changeRequest)
                changeRequestMapper.updateDecision(changeRequest.changeRequestId, ChangeRequestStatus.REJECTED, userId, NOW)

                // when
                val updated = changeRequestMapper.updateDecision(changeRequest.changeRequestId, ChangeRequestStatus.APPROVED, userId, NOW)

                // then
                assertThat(updated).isEqualTo(0)
                assertThat(changeRequestMapper.findChangeRequest(changeRequest.changeRequestId)?.status).isEqualTo(ChangeRequestStatus.REJECTED)
            }
        }
    }

    @Nested
    @DisplayName("findChangeRequestForUpdate - 실행하려고 변경안을 잠그고 읽는다")
    inner class FindChangeRequestForUpdate {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `있는 번호면 그 줄을 읽고 없는 번호면 null 이다`() {
                // given
                val changeRequest = proposed()
                changeRequestMapper.insertChangeRequest(changeRequest)

                // when
                val found = changeRequestMapper.findChangeRequestForUpdate(changeRequest.changeRequestId)
                val missing = changeRequestMapper.findChangeRequestForUpdate(-1)

                // then
                assertThat(found).isEqualTo(changeRequest)
                assertThat(missing).isNull()
            }
        }
    }

    @Nested
    @DisplayName("updateExecution - 승인됨인 변경안을 실행됨이나 실행 실패로 고친다")
    inner class UpdateExecution {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `승인됨이면 실행 실패와 시각과 까닭을 남기고 한 줄이라고 돌려준다`() {
                // given
                val changeRequest = proposed()
                changeRequestMapper.insertChangeRequest(changeRequest)
                changeRequestMapper.updateDecision(changeRequest.changeRequestId, ChangeRequestStatus.APPROVED, userId, NOW)

                // when
                val updated = changeRequestMapper.updateExecution(changeRequest.changeRequestId, ChangeRequestStatus.FAILED, NOW, "자리가 바뀜")

                // then
                assertThat(updated).isEqualTo(1)
                assertThat(changeRequestMapper.findChangeRequest(changeRequest.changeRequestId)).isEqualTo(
                    changeRequest.copy(
                        status = ChangeRequestStatus.FAILED,
                        decidedBy = userId,
                        decidedAt = NOW,
                        executedAt = NOW,
                        failureReason = "자리가 바뀜",
                    ),
                )
            }

            @Test
            fun `승인됨이 아니면 고치지 않고 0 줄이라고 돌려준다`() {
                // given: 아직 등록됨이다
                val changeRequest = proposed()
                changeRequestMapper.insertChangeRequest(changeRequest)

                // when
                val updated = changeRequestMapper.updateExecution(changeRequest.changeRequestId, ChangeRequestStatus.EXECUTED, NOW, null)

                // then
                assertThat(updated).isEqualTo(0)
                assertThat(changeRequestMapper.findChangeRequest(changeRequest.changeRequestId)).isEqualTo(changeRequest)
            }
        }
    }

    private fun proposed(proposedAt: LocalDateTime = NOW) = ChangeRequest(
        changeRequestId = changeRequestMapper.findNextChangeRequestId(),
        workOrderId = workOrderId,
        status = ChangeRequestStatus.PROPOSED,
        toEquipmentId = refs.eq05,
        toWorkDate = DAY,
        fromEquipmentId = refs.eq03,
        fromWorkDate = DAY,
        fromStartAt = DAY.atTime(8, 0),
        fromEndAt = DAY.atTime(11, 20),
        previewStartAt = DAY.atTime(19, 0),
        previewEndAt = DAY.atTime(23, 10),
        previewJson = """{"workOrderNo":"${refs.b}","waitingAssemblies":[]}""",
        reason = "eq03 고장",
        proposedBy = userId,
        proposedAt = proposedAt,
        decidedBy = null,
        decidedAt = null,
        executedAt = null,
        failureReason = null,
    )

    companion object {
        private val DAY: LocalDate = LocalDate.of(2026, 11, 24)
        private val NOW: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
        private const val NO_PASSWORD = "-"
    }
}
