package com.minierp.core.mes.workorder.policy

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
                val preceding = PrecedingWorkDto(MOLD, DAY, DAY.atTime(19, 0))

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
                val preceding = PrecedingWorkDto(OTHER_MOLD, DAY.minusDays(1), DAY.atTime(2, 0))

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
                val preceding = PrecedingWorkDto(MOLD, DAY, DAY.atTime(10, 0))

                // when
                val slot = slotOf(preceding, now = DAY.atTime(13, 50))

                // then
                assertThat(slot.startAt).isEqualTo(DAY.atTime(13, 50))
                assertThat(slot.endAt).isEqualTo(DAY.atTime(18, 0))
            }

            @Test
            fun `끝이 작업일의 끝(다음 날 06시)과 같으면 들어간다`() {
                // given: 01:50 + 4시간 10분 = 06:00
                val preceding = PrecedingWorkDto(MOLD, DAY, DAY.plusDays(1).atTime(1, 50))

                // when
                val slot = slotOf(preceding)

                // then
                assertThat(slot.endAt).isEqualTo(DAY.plusDays(1).atTime(6, 0))
                assertThat(slot.fitsInWorkDay).isTrue()
            }

            @Test
            fun `끝이 작업일의 끝을 넘으면 들어가지 않는다고 알린다`() {
                // given: WOC-02-2. 03:00 + 4시간 10분 = 07:10
                val preceding = PrecedingWorkDto(MOLD, DAY, DAY.plusDays(1).atTime(3, 0))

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
    ) = MoveSlotCalculator.slotOf(
        workDate = DAY,
        moldId = MOLD,
        preceding = preceding,
        now = now,
        plannedQty = 600,
        cavityCount = 2,
        cycleTimeSec = BigDecimal("50"),
        setupMinutes = 60,
    )

    companion object {
        private val DAY: LocalDate = LocalDate.of(2026, 11, 24)
        private const val MOLD = 1L
        private const val OTHER_MOLD = 2L
    }
}
