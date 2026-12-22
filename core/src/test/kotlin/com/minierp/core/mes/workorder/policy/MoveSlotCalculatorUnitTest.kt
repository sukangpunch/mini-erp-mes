package com.minierp.core.mes.workorder.policy

import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.dto.internal.PrecedingWorkDto
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

class MoveSlotCalculatorUnitTest {

    @Nested
    @DisplayName("slotOf - 옮겨 간 설비의 그 작업일에 붙일 자리를 계산한다")
    inner class SlotOf {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그날 마지막 작업 뒤에 붙이고 같은 금형이면 셋업 없이 사이클 수와 사이클 타임으로 끝을 정한다`() {
                // given: WOC-02-1. 그날 C 가 19:00 에 끝나고 금형이 같다. 600개 / 칸 2 = 300사이클 x 50초
                val preceding = released(MOLD, DAY, DAY.atTime(19, 0))

                // when
                val slot = slotOf(preceding)

                // then
                assertThat(slot.startAt).isEqualTo(DAY.atTime(19, 0))
                assertThat(slot.endAt).isEqualTo(DAY.atTime(23, 10))
                assertThat(slot.needsSetup).isFalse()
            }

            @Test
            fun `그날 작업이 없으면 작업일의 시작에 붙이고 앞의 금형이 다르면 셋업을 더한다`() {
                // given: 앞의 작업은 전날의 다른 금형이다
                val preceding = released(OTHER_MOLD, DAY.minusDays(1), DAY.atTime(2, 0))

                // when
                val slot = slotOf(preceding)

                // then: 06:00 + 셋업 60분 + 4시간 10분
                assertThat(slot.startAt).isEqualTo(DAY.atTime(6, 0))
                assertThat(slot.endAt).isEqualTo(DAY.atTime(11, 10))
                assertThat(slot.needsSetup).isTrue()
            }

            @Test
            fun `앞의 작업이 없으면 금형이 올라가 있지 않아 셋업을 더한다`() {
                // given: 따로 준비할 것이 없다. 처음 쓰는 설비다

                // when
                val slot = slotOf(null)

                // then
                assertThat(slot.needsSetup).isTrue()
                assertThat(slot.endAt).isEqualTo(DAY.atTime(11, 10))
            }

            @Test
            fun `오늘 작업일이면 지금보다 앞에서 시작하지 않는다`() {
                // given: WOC-08. 그날 마지막 작업은 10:00 에 끝났고 지금은 13:50 이다
                val preceding = released(MOLD, DAY, DAY.atTime(10, 0))

                // when
                val slot = slotOf(preceding, now = DAY.atTime(13, 50))

                // then
                assertThat(slot.startAt).isEqualTo(DAY.atTime(13, 50))
                assertThat(slot.endAt).isEqualTo(DAY.atTime(18, 0))
            }

            @Test
            fun `앞 작업이 계획한 끝을 넘겨 돌고 있으면 지금에 남은 사이클을 찍는 시간을 더해 끝을 어림한다`() {
                // given: WOC-12-1. 10:00 에 끝날 계획이었는데 13:00 인 지금 560개가 남았다. 280사이클 x 50초
                val preceding = running(planEndAt = DAY.atTime(10, 0), remainingQty = 560)

                // when
                val slot = slotOf(preceding, now = DAY.atTime(13, 0))

                // then
                assertThat(slot.startAt).isEqualTo(DAY.atTime(16, 53, 20))
            }

            @Test
            fun `남은 수량이 칸 수로 나누어떨어지지 않으면 사이클을 올려 센다`() {
                // given: 3개 남았고 칸이 2개라 2사이클이다
                val preceding = running(planEndAt = DAY.atTime(10, 0), remainingQty = 3)

                // when
                val slot = slotOf(preceding, now = DAY.atTime(13, 0))

                // then
                assertThat(slot.startAt).isEqualTo(DAY.atTime(13, 1, 40))
            }

            @Test
            fun `돌고 있어도 계획한 끝이 지금보다 뒤면 계획한 끝을 쓰고 다 만들었으면 지금이다`() {
                // given
                val onTime = running(planEndAt = DAY.atTime(15, 0), remainingQty = 560)
                val done = running(planEndAt = DAY.atTime(10, 0), remainingQty = 0)

                // when & then
                assertThat(slotOf(onTime, now = DAY.atTime(13, 0)).startAt).isEqualTo(DAY.atTime(15, 0))
                assertThat(slotOf(done, now = DAY.atTime(13, 0)).startAt).isEqualTo(DAY.atTime(13, 0))
            }

            @Test
            fun `늦게 도는 작업 뒤에 기다리는 앞 작업은 늦은 만큼 끝이 밀린다`() {
                // given: WOC-12-2. 도는 작업은 10:00 끝 계획인데 13:00 에 560개가 남아 16:53:20 에 끝난다. 6시간 53분 20초 늦다
                val running = running(planEndAt = DAY.atTime(10, 0), remainingQty = 560)
                val waiting = released(MOLD, DAY, DAY.atTime(12, 0))

                // when
                val slot = slotOf(waiting, now = DAY.atTime(13, 0), running = running)

                // then: 12:00 + 6:53:20
                assertThat(slot.startAt).isEqualTo(DAY.atTime(18, 53, 20))
            }

            @Test
            fun `도는 작업이 계획 안에 있거나 다른 날이면 기다리는 앞 작업의 계획한 끝을 그대로 쓴다`() {
                // given: 도는 작업이 14:00 끝 계획이라 13:00 에는 늦지 않았다. 다른 날에 도는 작업은 그날의 줄과 상관없다
                val onTime = running(planEndAt = DAY.atTime(14, 0), remainingQty = 560)
                val otherDay = onTime.copy(workDate = DAY.minusDays(1), plannedEndAt = DAY.atTime(5, 0))
                val waiting = released(MOLD, DAY, DAY.atTime(16, 0))

                // when & then
                assertThat(slotOf(waiting, now = DAY.atTime(13, 0), running = onTime).startAt).isEqualTo(DAY.atTime(16, 0))
                assertThat(slotOf(waiting, now = DAY.atTime(13, 0), running = otherDay).startAt).isEqualTo(DAY.atTime(16, 0))
            }

            @Test
            fun `다 만들고 마감을 기다리는 작업은 기다리는 앞 작업을 밀지 않는다`() {
                // given: 08:00 끝 계획인 작업이 다 만들었지만 성형품을 기다려 RUNNING 으로 남았다
                val finished = running(planEndAt = DAY.atTime(8, 0), remainingQty = 0)
                val waiting = released(MOLD, DAY, DAY.atTime(16, 0))

                // when
                val slot = slotOf(waiting, now = DAY.atTime(13, 0), running = finished)

                // then
                assertThat(slot.startAt).isEqualTo(DAY.atTime(16, 0))
            }

            @Test
            fun `끝이 작업일의 끝(다음 날 06시)과 같으면 들어간다`() {
                // given: 01:50 + 4시간 10분 = 06:00
                val preceding = released(MOLD, DAY, DAY.plusDays(1).atTime(1, 50))

                // when
                val slot = slotOf(preceding)

                // then
                assertThat(slot.endAt).isEqualTo(DAY.plusDays(1).atTime(6, 0))
                assertThat(slot.fitsInWorkDay).isTrue()
            }

            @Test
            fun `끝이 작업일의 끝을 넘으면 들어가지 않는다고 알린다`() {
                // given: WOC-02-2. 03:00 + 4시간 10분 = 07:10
                val preceding = released(MOLD, DAY, DAY.plusDays(1).atTime(3, 0))

                // when
                val slot = slotOf(preceding)

                // then
                assertThat(slot.endAt).isEqualTo(DAY.plusDays(1).atTime(7, 10))
                assertThat(slot.fitsInWorkDay).isFalse()
            }
        }
    }

    private fun slotOf(
        preceding: PrecedingWorkDto?,
        now: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0),
        running: PrecedingWorkDto? = null,
    ) = MoveSlotCalculator.slotOf(
        workDate = DAY,
        moldId = MOLD,
        preceding = preceding,
        running = running,
        now = now,
        plannedQty = 600,
        cavityCount = 2,
        cycleTimeSec = BigDecimal("50"),
        setupMinutes = 60,
    )

    private fun released(
        moldId: Long,
        workDate: LocalDate,
        plannedEndAt: LocalDateTime,
    ) = PrecedingWorkDto(moldId, workDate, plannedEndAt, WorkOrderStatus.RELEASED, 600, 2, BigDecimal("50"))

    private fun running(
        planEndAt: LocalDateTime,
        remainingQty: Long,
    ) = PrecedingWorkDto(MOLD, DAY, planEndAt, WorkOrderStatus.RUNNING, remainingQty, 2, BigDecimal("50"))

    companion object {
        private val DAY: LocalDate = LocalDate.of(2026, 11, 24)
        private const val MOLD = 1L
        private const val OTHER_MOLD = 2L
    }
}
