package com.minierp.core.mes.dispatch.policy

import com.minierp.core.mes.dispatch.dto.internal.OrderMessageDto
import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.domain.GameClockChange
import com.minierp.core.master.domain.Equipment
import com.minierp.core.mes.workorder.dto.internal.UnfinishedWorkOrderDto
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

class DispatchMessageCalculatorUnitTest {

    @Nested
    @DisplayName("clockMessage - 시계의 줄을 시계 공지로 바꾼다")
    inner class ClockMessage {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `지금 시각이 아니라 그 줄의 기준과 배속을 담는다 (PUB-01-2)`() {
                // given
                val change = GameClockChange(1, ClockChangeType.START, at(3, 10, 0), at(3, 10, 0), 288)

                // when
                val message = DispatchMessageCalculator.clockMessage(change)

                // then
                assertThat(message.baseReal).isEqualTo(at(3, 10, 0))
                assertThat(message.baseGame).isEqualTo(at(3, 10, 0))
                assertThat(message.speed).isEqualTo(288)
                assertThat(message.paused).isFalse()
            }

            @Test
            fun `멈춘 줄이면 멈춤이고 다시 간 줄이면 멈추지 않음이다 (PUB-01-3)`() {
                // given
                val paused = GameClockChange(2, ClockChangeType.PAUSE, at(3, 10, 1), at(3, 14, 48), 288)
                val resumed = GameClockChange(3, ClockChangeType.RESUME, at(3, 10, 3), at(3, 14, 48), 288)

                // when & then
                assertThat(DispatchMessageCalculator.clockMessage(paused).paused).isTrue()
                assertThat(DispatchMessageCalculator.clockMessage(resumed).paused).isFalse()
            }
        }
    }

    @Nested
    @DisplayName("orderLists - 설비마다 작업지시 목록을 만든다")
    inner class OrderLists {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `설비마다 하나씩 만들고 할 일이 없는 설비는 빈 목록이다 (PUB-02-1)`() {
                // given
                val orders = listOf(order(1, "WO-B", at(3, 6, 0)))

                // when
                val lists = DispatchMessageCalculator.orderLists(listOf(EQ01, EQ02), orders, at(3, 5, 0), at(4, 6, 0))

                // then
                assertThat(lists.map { it.equipment }).containsExactly("eq01", "eq02")
                assertThat(lists.map { it.orders.size }).containsExactly(1, 0)
                assertThat(lists).allSatisfy {
                    assertThat(it.publishedAt).isEqualTo(at(3, 5, 0))
                    assertThat(it.validUntil).isEqualTo(at(4, 6, 0))
                }
            }

            @Test
            fun `작업지시를 시작 시각 순으로 담는다 (PUB-02-2)`() {
                // given: 전날 시작해 도는 A 가 뒤에 들어와도 앞에 선다
                val orders = listOf(order(1, "WO-B", at(3, 6, 0)), order(1, "WO-A", at(2, 6, 0)))

                // when
                val lists = DispatchMessageCalculator.orderLists(listOf(EQ01), orders, at(3, 5, 0), at(4, 6, 0))

                // then
                assertThat(lists.single().orders.map(OrderMessageDto::workOrder)).containsExactly("WO-A", "WO-B")
            }

            @Test
            fun `등록되지 않은 설비의 작업지시는 담지 않는다`() {
                // given
                val orders = listOf(order(99, "WO-X", at(3, 6, 0)))

                // when
                val lists = DispatchMessageCalculator.orderLists(listOf(EQ01), orders, at(3, 5, 0), at(4, 6, 0))

                // then
                assertThat(lists.single().orders).isEmpty()
            }

            @Test
            fun `작업지시의 칸을 계약의 이름으로 옮긴다`() {
                // given
                val orders = listOf(UnfinishedWorkOrderDto(1, "WO-20260703-000007", "M-SM1-LH", "S-SM1-LH", 700, at(3, 6, 0), at(3, 16, 41), "SO-1", 1))

                // when
                val order = DispatchMessageCalculator.orderLists(listOf(EQ01), orders, at(3, 5, 0), at(4, 6, 0)).single().orders.single()

                // then
                assertThat(order).isEqualTo(OrderMessageDto("WO-20260703-000007", "M-SM1-LH", "S-SM1-LH", 700, at(3, 6, 0), at(3, 16, 41)))
            }
        }
    }

    @Nested
    @DisplayName("validUntil - 목록으로 찍어도 되는 마지막 시각을 정한다")
    inner class ValidUntil {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `계획한 날의 다음 근무일 06시다 (PUB-03-1)`() {
                // when & then
                assertThat(DispatchMessageCalculator.validUntil(LocalDate.of(2026, 7, 3), LocalDate.of(2026, 7, 4))).isEqualTo(at(4, 6, 0))
            }

            @Test
            fun `다음 날이 쉬는 날이면 그다음 근무일 06시다`() {
                // when & then
                assertThat(DispatchMessageCalculator.validUntil(LocalDate.of(2026, 7, 3), LocalDate.of(2026, 7, 5))).isEqualTo(at(5, 6, 0))
            }

            @Test
            fun `달력에 다음 근무일이 없으면 다음 날 06시다`() {
                // when & then
                assertThat(DispatchMessageCalculator.validUntil(LocalDate.of(2026, 7, 3), null)).isEqualTo(at(4, 6, 0))
            }
        }
    }

    private fun order(
        equipmentId: Long,
        workOrderNo: String,
        startAt: LocalDateTime,
    ) = UnfinishedWorkOrderDto(equipmentId, workOrderNo, "M-01", "S-LH", 100, startAt, startAt.plusHours(6), "SO-1", 1)

    private fun at(
        day: Int,
        hour: Int,
        minute: Int,
    ): LocalDateTime = LocalDateTime.of(2026, 7, day, hour, minute)

    companion object {
        private val EQ01 = Equipment(1, 10, "eq01", "사출기 1", 850)
        private val EQ02 = Equipment(2, 10, "eq02", "사출기 2", 850)
    }
}
