package com.minierp.core.mes.workorder.service

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.exception.MasterErrorCode.EQUIPMENT_NOT_FOUND
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.dto.internal.ChangeTargetDto
import com.minierp.core.mes.workorder.dto.internal.DestinationDto
import com.minierp.core.mes.workorder.dto.internal.NeighborWorkDto
import com.minierp.core.mes.workorder.dto.internal.PrecedingWorkDto
import com.minierp.core.mes.workorder.dto.internal.SetupAddedDto
import com.minierp.core.mes.workorder.dto.internal.WaitingAssemblyDto
import com.minierp.core.mes.workorder.dto.internal.WorkOrderChangePreviewDto
import com.minierp.core.mes.workorder.dto.internal.WorkOrderPlaceDto
import com.minierp.core.mes.workorder.event.WorkOrderMovedEvent
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.ASSEMBLY_BEFORE_MOLDING
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.CHANGE_NOT_ALLOWED
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.MOLD_BOOKED_ON_OTHER_EQUIPMENT
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.NOT_CHANGEABLE
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.NO_ROOM_IN_WORK_DAY
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.WORK_ORDER_NOT_FOUND
import com.minierp.core.mes.workorder.mapper.WorkOrderChangeMapper
import com.minierp.core.mes.workorder.mapper.WorkOrderMapper
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.springframework.context.ApplicationEventPublisher
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class WorkOrderChangeServiceUnitTest {

    private val workOrderChangeMapper = mockk<WorkOrderChangeMapper>()
    private val workOrderMapper = mockk<WorkOrderMapper>()
    private val applicationEventPublisher = mockk<ApplicationEventPublisher>()
    private val clock = Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL)
    private val workOrderChangeService =
        WorkOrderChangeService(workOrderChangeMapper, workOrderMapper, applicationEventPublisher, clock, SETUP_MINUTES)

    @BeforeEach
    fun `기본은 옮길 수 있는 사출 B 와 eq05 다`() {
        every { workOrderChangeMapper.findChangeTarget("B") } returns MOLDING
        every { workOrderChangeMapper.findDestination("eq05", MOLD) } returns DestinationDto(EQ05, "eq05", BigDecimal("50"))
        every { workOrderChangeMapper.countWorkingDay(any()) } returns 1
        every { workOrderChangeMapper.findNextWorkingDay(DAY) } returns NEXT_DAY
        every { workOrderChangeMapper.findNextWorkingDay(NEXT_DAY) } returns LocalDate.of(2026, 11, 26)
        every { workOrderChangeMapper.findPrecedingWork(EQ05, any(), B_ID) } returns preceding(DAY.atTime(19, 0))
        every { workOrderChangeMapper.findRunningWork(any(), any()) } returns null
        every { workOrderChangeMapper.findWorkBefore(any(), any(), any()) } returns null
        every { workOrderChangeMapper.findWorkAfter(any(), any(), any()) } returns null
        every { workOrderChangeMapper.countMoldOverlaps(MOLD, EQ05, any(), any(), B_ID) } returns 0
        every { workOrderChangeMapper.findWaitingAssemblies(ASSEMBLY_ORDER, any()) } returns emptyList()
    }

    @Nested
    @DisplayName("preview - 작업지시를 옮겼을 때의 자리와 영향을 계산한다")
    inner class Preview {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `옮기기 전과 뒤의 자리와 수주 줄의 납기를 돌려준다`() {
                // given: @BeforeEach

                // when
                val preview = workOrderChangeService.preview("B", "eq05", DAY)

                // then
                // 번호는 변경안에 남긴다(APV-03)
                assertThat(preview.workOrderId).isEqualTo(B_ID)
                assertThat(preview.from).isEqualTo(WorkOrderPlaceDto(EQ03, "eq03", DAY, DAY.atTime(8, 0), DAY.atTime(11, 20)))
                assertThat(preview.to).isEqualTo(WorkOrderPlaceDto(EQ05, "eq05", DAY, DAY.atTime(19, 0), DAY.atTime(23, 10)))
                assertThat(preview.needsSetup).isFalse()
                assertThat(preview.orderNo).isEqualTo("SO-1")
                assertThat(preview.dueDate).isEqualTo(DUE_DATE)
                assertThat(preview.dueAtRisk).isFalse()
            }

            @Test
            fun `사출은 옮긴 날의 다음 근무일보다 앞의 조립을 기다리는 조립으로 본다`() {
                // given: 11-25 로 옮기면 다음 근무일은 11-26 이다
                val waiting = WaitingAssemblyDto("D", "as01", NEXT_DAY)
                every { workOrderChangeMapper.findWaitingAssemblies(ASSEMBLY_ORDER, LocalDate.of(2026, 11, 26)) } returns listOf(waiting)

                // when
                val preview = workOrderChangeService.preview("B", "eq05", NEXT_DAY)

                // then
                assertThat(preview.waitingAssemblies).containsExactly(waiting)
            }

            @Test
            fun `사출의 다음 근무일이 납기보다 늦으면 납기가 위험하다`() {
                // given: 11-27 로 옮기면 조립은 11-30 부터다. 납기는 11-27 이다
                every { workOrderChangeMapper.findNextWorkingDay(DUE_DATE) } returns LocalDate.of(2026, 11, 30)

                // when
                val preview = workOrderChangeService.preview("B", "eq05", DUE_DATE)

                // then
                assertThat(preview.dueAtRisk).isTrue()
            }

            @Test
            fun `조립은 사출의 다음 근무일 이후면 받고 그 작업일이 납기보다 늦으면 납기가 위험하다`() {
                // given: 사출의 마지막 작업일은 11-24 이고 조립을 11-30 으로 옮긴다
                val late = LocalDate.of(2026, 11, 30)
                every { workOrderChangeMapper.findChangeTarget("D") } returns ASSEMBLY
                every { workOrderChangeMapper.findDestination("as01", JIG) } returns DestinationDto(AS01, "as01", BigDecimal("30"))
                every { workOrderChangeMapper.findLastMoldingWorkDate(ASSEMBLY_ORDER) } returns DAY
                every { workOrderChangeMapper.findPrecedingWork(AS01, late, D_ID) } returns null
                every { workOrderChangeMapper.countMoldOverlaps(JIG, AS01, any(), any(), D_ID) } returns 0

                // when
                val preview = workOrderChangeService.preview("D", "as01", late)

                // then: 받침대가 올라가 있지 않아 셋업이 있다. 조립에는 기다리는 조립이 없다
                assertThat(preview.needsSetup).isTrue()
                assertThat(preview.waitingAssemblies).isEmpty()
                assertThat(preview.dueAtRisk).isTrue()
            }

            @Test
            fun `성형품을 기다리는 조립은 원래 날짜보다 앞이 아니면 사출의 다음 근무일 전이어도 받는다`() {
                // given: WOC-05-2. 사출이 조립과 같은 11-25 에 이어 붙어 조립은 11-26 부터지만 D 는 11-25 에 있다
                every { workOrderChangeMapper.findChangeTarget("D") } returns ASSEMBLY
                every { workOrderChangeMapper.findDestination("as02", JIG) } returns DestinationDto(AS02, "as02", BigDecimal("30"))
                every { workOrderChangeMapper.findLastMoldingWorkDate(ASSEMBLY_ORDER) } returns NEXT_DAY
                every { workOrderChangeMapper.findPrecedingWork(AS02, NEXT_DAY, D_ID) } returns null
                every { workOrderChangeMapper.countMoldOverlaps(JIG, AS02, any(), any(), D_ID) } returns 0

                // when
                val preview = workOrderChangeService.preview("D", "as02", NEXT_DAY)

                // then
                assertThat(preview.to.equipmentCode).isEqualTo("as02")
            }

            @Test
            fun `원래 설비에서 빠진 작업의 앞뒤 금형이 다르면 뒤 작업에 셋업이 생긴다고 알린다`() {
                // given: WOC-11-1. eq03 에서 B(M-01) 앞은 P(M-02), 뒤는 X(M-01)
                every { workOrderChangeMapper.findWorkBefore(EQ03, DAY.atTime(8, 0), B_ID) } returns NeighborWorkDto("P", OTHER_MOLD)
                every { workOrderChangeMapper.findWorkAfter(EQ03, DAY.atTime(8, 0), B_ID) } returns NeighborWorkDto("X", MOLD)

                // when
                val preview = workOrderChangeService.preview("B", "eq05", DAY)

                // then
                assertThat(preview.setupAddedWorkOrders).containsExactly(SetupAddedDto("X", "eq03"))
            }

            @Test
            fun `원래 설비에서 뒤 작업이 앞 작업과 금형이 같거나 B 와 금형이 다르면 셋업이 새로 생기지 않는다`() {
                // given: 앞뒤가 모두 M-01 이거나, 뒤가 처음부터 다른 금형이라 이미 셋업이 계획돼 있다
                every { workOrderChangeMapper.findWorkBefore(EQ03, DAY.atTime(8, 0), B_ID) } returns NeighborWorkDto("P", MOLD)
                every { workOrderChangeMapper.findWorkAfter(EQ03, DAY.atTime(8, 0), B_ID) } returns NeighborWorkDto("X", MOLD)
                val sameMold = workOrderChangeService.preview("B", "eq05", DAY)
                every { workOrderChangeMapper.findWorkAfter(EQ03, DAY.atTime(8, 0), B_ID) } returns NeighborWorkDto("X", OTHER_MOLD)

                // when
                val alreadySetup = workOrderChangeService.preview("B", "eq05", DAY)

                // then
                assertThat(sameMold.setupAddedWorkOrders).isEmpty()
                assertThat(alreadySetup.setupAddedWorkOrders).isEmpty()
            }

            @Test
            fun `옮겨 갈 설비에서 늦게 도는 작업 뒤에 기다리는 작업이 있으면 그 끝을 늦은 만큼 밀어 붙인다`() {
                // given: WOC-12-2. 오늘 eq05 의 E 는 08:00 끝 계획인데 560개가 남아 12:53:20 에 끝난다. 그 뒤 F 는 10:00 끝 계획이다
                val today = NOW.toLocalDate()
                every { workOrderChangeMapper.findNextWorkingDay(today) } returns DAY
                every { workOrderChangeMapper.findRunningWork(EQ05, today) } returns
                    PrecedingWorkDto(MOLD, today, today.atTime(8, 0), WorkOrderStatus.RUNNING, 560, 2, BigDecimal("50"))
                every { workOrderChangeMapper.findPrecedingWork(EQ05, today, B_ID) } returns
                    PrecedingWorkDto(MOLD, today, today.atTime(10, 0), WorkOrderStatus.RELEASED, 600, 2, BigDecimal("50"))

                // when
                val preview = workOrderChangeService.preview("B", "eq05", today)

                // then: 10:00 + 4:53:20
                assertThat(preview.to.startAt).isEqualTo(today.atTime(14, 53, 20))
            }

            @Test
            fun `같은 설비에서 날짜만 옮겨 여전히 뒤 작업의 바로 앞에 서면 그 뒤 작업에 셋업이 생기지 않는다`() {
                // given: eq03 의 P(M-02), B(M-01), X(M-01). B 를 eq03 의 다음 날로 옮겨도 X 바로 앞은 B 다
                every { workOrderChangeMapper.findDestination("eq03", MOLD) } returns DestinationDto(EQ03, "eq03", BigDecimal("40"))
                every { workOrderChangeMapper.findPrecedingWork(EQ03, NEXT_DAY, B_ID) } returns preceding(DAY.atTime(7, 0), moldId = OTHER_MOLD)
                every { workOrderChangeMapper.countMoldOverlaps(MOLD, EQ03, any(), any(), B_ID) } returns 0
                every { workOrderChangeMapper.findWorkBefore(EQ03, DAY.atTime(8, 0), B_ID) } returns NeighborWorkDto("P", OTHER_MOLD)
                every { workOrderChangeMapper.findWorkAfter(EQ03, any(), B_ID) } returns NeighborWorkDto("X", MOLD)
                val stillBefore = workOrderChangeService.preview("B", "eq03", NEXT_DAY)
                every { workOrderChangeMapper.findWorkAfter(EQ03, NEXT_DAY.atTime(6, 0), B_ID) } returns NeighborWorkDto("Z", MOLD)

                // when: B 가 X 를 지나 더 뒤로 가면 X 바로 앞은 P 가 된다
                val passedX = workOrderChangeService.preview("B", "eq03", NEXT_DAY)

                // then
                assertThat(stillBefore.setupAddedWorkOrders).isEmpty()
                assertThat(passedX.setupAddedWorkOrders).containsExactly(SetupAddedDto("X", "eq03"))
            }

            @Test
            fun `옮겨 간 설비에서 바로 뒤 작업이 앞 작업과 같은 금형이고 옮긴 작업과 다르면 셋업이 생긴다고 알린다`() {
                // given: eq05 의 C(M-02) 뒤 다음 날 06:00 의 Y(M-02) 사이에 B(M-01)가 끼어든다
                every { workOrderChangeMapper.findPrecedingWork(EQ05, DAY, B_ID) } returns preceding(DAY.atTime(19, 0), moldId = OTHER_MOLD)
                every { workOrderChangeMapper.findWorkAfter(EQ05, DAY.atTime(19, 0), B_ID) } returns NeighborWorkDto("Y", OTHER_MOLD)

                // when
                val preview = workOrderChangeService.preview("B", "eq05", DAY)

                // then: B 자신도 금형을 바꿔 단다
                assertThat(preview.needsSetup).isTrue()
                assertThat(preview.setupAddedWorkOrders).containsExactly(SetupAddedDto("Y", "eq05"))
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 작업지시와 없는 설비는 NOT_FOUND 다`() {
                // given
                every { workOrderChangeMapper.findChangeTarget("NOPE") } returns null
                every { workOrderChangeMapper.findDestination("eq99", MOLD) } returns null

                // when & then
                assertThatThrownBy { workOrderChangeService.preview("NOPE", "eq05", DAY) }
                    .isInstanceOf(BusinessException::class.java).extracting("errorCode").isEqualTo(WORK_ORDER_NOT_FOUND)
                assertThatThrownBy { workOrderChangeService.preview("B", "eq99", DAY) }
                    .isInstanceOf(BusinessException::class.java).extracting("errorCode").isEqualTo(EQUIPMENT_NOT_FOUND)
            }

            @Test
            fun `내려간 상태가 아니면 NOT_CHANGEABLE 이다`() {
                // given: WOC-01
                every { workOrderChangeMapper.findChangeTarget("B") } returns MOLDING.copy(status = WorkOrderStatus.CLOSED)

                // when & then
                assertThatThrownBy { workOrderChangeService.preview("B", "eq05", DAY) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode", "details").containsExactly(NOT_CHANGEABLE, listOf("B: CLOSED"))
            }

            @Test
            fun `같은 자리와 금형을 올릴 수 없는 설비와 지난 작업일과 쉬는 날은 까닭을 모아 CHANGE_NOT_ALLOWED 다`() {
                // given: WOC-06, WOC-08, WOC-10
                every { workOrderChangeMapper.findDestination("eq03", MOLD) } returns DestinationDto(EQ03, "eq03", BigDecimal("40"))
                every { workOrderChangeMapper.findDestination("as01", MOLD) } returns DestinationDto(AS01, "as01", null)
                every { workOrderChangeMapper.countWorkingDay(LocalDate.of(2026, 11, 28)) } returns 0

                // when & then
                assertThatThrownBy { workOrderChangeService.preview("B", "eq03", DAY) }
                    .extracting("errorCode", "details").containsExactly(CHANGE_NOT_ALLOWED, listOf("지금과 같은 설비와 작업일입니다"))
                assertThatThrownBy { workOrderChangeService.preview("B", "as01", LocalDate.of(2026, 11, 28)) }
                    .extracting("errorCode", "details")
                    .containsExactly(CHANGE_NOT_ALLOWED, listOf("as01 에는 금형 M-01 을 올릴 수 없습니다", "2026-11-28 은 근무일이 아닙니다"))
                assertThatThrownBy { workOrderChangeService.preview("B", "eq05", LocalDate.of(2026, 11, 22)) }
                    .extracting("errorCode", "details").containsExactly(CHANGE_NOT_ALLOWED, listOf("2026-11-22 은 지난 작업일입니다"))
            }

            @Test
            fun `조립을 사출의 다음 근무일보다 앞으로 옮기면 ASSEMBLY_BEFORE_MOLDING 이다`() {
                // given: WOC-05. 사출의 마지막 작업일이 11-24 라 조립은 11-25 부터다
                every { workOrderChangeMapper.findChangeTarget("D") } returns ASSEMBLY
                every { workOrderChangeMapper.findDestination("as01", JIG) } returns DestinationDto(AS01, "as01", BigDecimal("30"))
                every { workOrderChangeMapper.findLastMoldingWorkDate(ASSEMBLY_ORDER) } returns DAY

                // when & then
                assertThatThrownBy { workOrderChangeService.preview("D", "as01", DAY) }
                    .extracting("errorCode", "details").containsExactly(ASSEMBLY_BEFORE_MOLDING, listOf("2026-11-25 부터"))
            }

            @Test
            fun `작업일 안에 다 찍지 못하면 NO_ROOM_IN_WORK_DAY 에 계산한 자리를 담는다`() {
                // given: WOC-02-2. eq05 의 그날 마지막 작업이 다음 날 03:00 에 끝난다
                every { workOrderChangeMapper.findPrecedingWork(EQ05, DAY, B_ID) } returns preceding(NEXT_DAY.atTime(3, 0))

                // when & then
                assertThatThrownBy { workOrderChangeService.preview("B", "eq05", DAY) }
                    .extracting("errorCode", "details")
                    .containsExactly(NO_ROOM_IN_WORK_DAY, listOf("eq05 2026-11-24: 2026-11-25T03:00 ~ 2026-11-25T07:10"))
            }

            @Test
            fun `같은 금형이 그 시간에 다른 설비에 잡혀 있으면 MOLD_BOOKED_ON_OTHER_EQUIPMENT 다`() {
                // given: WOC-07
                every { workOrderChangeMapper.countMoldOverlaps(MOLD, EQ05, DAY.atTime(19, 0), DAY.atTime(23, 10), B_ID) } returns 1

                // when & then
                assertThatThrownBy { workOrderChangeService.preview("B", "eq05", DAY) }
                    .extracting("errorCode", "details")
                    .containsExactly(MOLD_BOOKED_ON_OTHER_EQUIPMENT, listOf("M-01, 2026-11-24T19:00 ~ 2026-11-24T23:10"))
            }
        }
    }

    @Nested
    @DisplayName("move - 미리보기의 자리로 작업지시를 옮긴다")
    inner class Move {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `옮겨 간 설비의 그날 마지막 순번 다음 번호로 옮기고 옮겼다고 알린다`() {
                // given: eq05 의 11-24 에는 C 가 1번이다(WOC-10)
                every { workOrderMapper.findMaxSeqNo(EQ05, DAY) } returns 1
                every { workOrderChangeMapper.updatePlace(B_ID, EQ05, DAY, 2, DAY.atTime(19, 0), DAY.atTime(23, 10)) } returns 1
                every { applicationEventPublisher.publishEvent(any<Any>()) } just runs

                // when
                workOrderChangeService.move(MOVE)

                // then: 설비가 들고 있는 목록을 커밋 뒤에 다시 보내도록 알린다(WOC-04)
                verify(exactly = 1) { workOrderChangeMapper.updatePlace(B_ID, EQ05, DAY, 2, DAY.atTime(19, 0), DAY.atTime(23, 10)) }
                verify(exactly = 1) { applicationEventPublisher.publishEvent(WorkOrderMovedEvent(B_ID)) }
            }

            @Test
            fun `그날 옮겨 간 설비에 작업이 없으면 1번이다`() {
                // given
                every { workOrderMapper.findMaxSeqNo(EQ05, DAY) } returns null
                every { workOrderChangeMapper.updatePlace(B_ID, EQ05, DAY, 1, any(), any()) } returns 1
                every { applicationEventPublisher.publishEvent(any<Any>()) } just runs

                // when
                workOrderChangeService.move(MOVE)

                // then
                verify(exactly = 1) { workOrderChangeMapper.updatePlace(B_ID, EQ05, DAY, 1, any(), any()) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `그사이 작업지시를 시작했으면 NOT_CHANGEABLE 이고 알리지 않는다`() {
                // given: 고친 줄이 없다
                every { workOrderMapper.findMaxSeqNo(EQ05, DAY) } returns 1
                every { workOrderChangeMapper.updatePlace(any(), any(), any(), any(), any(), any()) } returns 0

                // when & then
                assertThatThrownBy { workOrderChangeService.move(MOVE) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode", "details")
                    .containsExactly(NOT_CHANGEABLE, listOf("B"))
                verify(exactly = 0) { applicationEventPublisher.publishEvent(any<Any>()) }
            }
        }
    }

    // 계획대로 시작하지 않은 앞 작업
    private fun preceding(
        plannedEndAt: LocalDateTime,
        moldId: Long = MOLD,
    ) = PrecedingWorkDto(moldId, DAY, plannedEndAt, WorkOrderStatus.RELEASED, 600, 2, BigDecimal("50"))

    companion object {
        private val SEOUL: ZoneId = ZoneId.of("Asia/Seoul")
        private val NOW: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
        private val DAY: LocalDate = LocalDate.of(2026, 11, 24)
        private val NEXT_DAY: LocalDate = LocalDate.of(2026, 11, 25)
        private val DUE_DATE: LocalDate = LocalDate.of(2026, 11, 27)
        private const val SETUP_MINUTES = 60L
        private const val MOLD = 1L
        private const val JIG = 2L
        private const val OTHER_MOLD = 4L
        private const val EQ03 = 3L
        private const val EQ05 = 5L
        private const val AS01 = 11L
        private const val AS02 = 12L
        private const val B_ID = 100L
        private const val D_ID = 200L
        private const val ASSEMBLY_ORDER = 20L

        private val MOLDING = ChangeTargetDto(
            B_ID, "B", WorkOrderStatus.RELEASED, EQ03, "eq03", MOLD, "M-01", 2, DAY, 600, DAY.atTime(8, 0), DAY.atTime(11, 20),
            productionOrderId = 21, parentProductionOrderId = ASSEMBLY_ORDER, orderNo = "SO-1", lineNo = 1, dueDate = DUE_DATE,
        )
        // B 를 eq03 에서 eq05 의 C 뒤로 옮기는 미리보기(WOC-02-1)
        private val MOVE = WorkOrderChangePreviewDto(
            workOrderId = B_ID,
            workOrderNo = "B",
            from = WorkOrderPlaceDto(EQ03, "eq03", DAY, DAY.atTime(8, 0), DAY.atTime(11, 20)),
            to = WorkOrderPlaceDto(EQ05, "eq05", DAY, DAY.atTime(19, 0), DAY.atTime(23, 10)),
            needsSetup = false,
            waitingAssemblies = emptyList(),
            setupAddedWorkOrders = emptyList(),
            orderNo = "SO-1",
            lineNo = 1,
            dueDate = DUE_DATE,
            dueAtRisk = false,
        )
        private val ASSEMBLY = ChangeTargetDto(
            D_ID, "D", WorkOrderStatus.RELEASED, AS01, "as01", JIG, "J-01", 1, NEXT_DAY, 600, NEXT_DAY.atTime(6, 0), NEXT_DAY.atTime(11, 0),
            productionOrderId = ASSEMBLY_ORDER, parentProductionOrderId = null, orderNo = "SO-1", lineNo = 1, dueDate = DUE_DATE,
        )
    }
}
