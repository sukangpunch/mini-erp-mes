package com.minierp.core.change.policy

import com.minierp.core.mes.workorder.dto.internal.SetupAddedDto
import com.minierp.core.mes.workorder.dto.internal.WaitingAssemblyDto
import com.minierp.core.mes.workorder.dto.internal.WorkOrderChangePreviewDto
import com.minierp.core.mes.workorder.dto.internal.WorkOrderPlaceDto
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate

class ChangeDriftCalculatorUnitTest {

    @Nested
    @DisplayName("driftOf - 승인 때의 미리보기와 지금의 미리보기가 달라진 까닭을 낸다")
    inner class DriftOf {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `견주는 것이 모두 같으면 null 이다`() {
                // given: 셋업이 생기는 작업지시와 납기 위험은 보여 주기만 하는 영향이라 견주지 않는다(APV-03)
                val now = APPROVED.copy(setupAddedWorkOrders = listOf(SetupAddedDto("X", "eq05")), dueAtRisk = true)

                // when & then
                assertThat(ChangeDriftCalculator.driftOf(APPROVED, now)).isNull()
            }

            @Test
            fun `시작과 끝이 10분 안에서 달라지면 같은 자리로 본다`() {
                // given: 등록과 시계 멈춤 사이에 흐른 몇 초, 늦게 온 기록으로 몇 분 밀린 것(2026-12-26에 사용자가 정함)
                val seconds = APPROVED.copy(to = PLACE.copy(startAt = DAY.atTime(19, 0, 3), endAt = DAY.atTime(23, 10, 3)))
                val tenMinutes = APPROVED.copy(to = PLACE.copy(startAt = DAY.atTime(19, 10), endAt = DAY.atTime(23, 0)))

                // when & then
                assertThat(ChangeDriftCalculator.driftOf(APPROVED, seconds)).isNull()
                assertThat(ChangeDriftCalculator.driftOf(APPROVED, tenMinutes)).isNull()
            }

            @Test
            fun `시작이 10분을 넘게 달라지면 다른 자리로 본다`() {
                // given
                val now = APPROVED.copy(to = PLACE.copy(startAt = DAY.atTime(19, 10, 1), endAt = DAY.atTime(23, 20, 1)))

                // when & then
                assertThat(ChangeDriftCalculator.driftOf(APPROVED, now)).startsWith("승인 때와 자리가 다릅니다")
            }

            @Test
            fun `작업일이 달라지면 시각이 가까워도 다른 자리로 본다`() {
                // given
                val now = APPROVED.copy(to = PLACE.copy(workDate = DAY.plusDays(1)))

                // when & then
                assertThat(ChangeDriftCalculator.driftOf(APPROVED, now)).startsWith("승인 때와 자리가 다릅니다")
            }

            @Test
            fun `시작이나 끝이나 설비가 바뀌면 승인 때와 지금의 자리를 함께 적는다`() {
                // given: APV-03-1. 앞 작업이 늦어져 20:30 에 붙는다
                val now = APPROVED.copy(to = PLACE.copy(startAt = DAY.atTime(20, 30), endAt = DAY.plusDays(1).atTime(0, 40)))

                // when & then
                assertThat(ChangeDriftCalculator.driftOf(APPROVED, now)).isEqualTo(
                    "승인 때와 자리가 다릅니다: eq05 2026-11-24T19:00 ~ 2026-11-24T23:10 → eq05 2026-11-24T20:30 ~ 2026-11-25T00:40",
                )
            }

            @Test
            fun `기다리게 되는 조립이 달라지면 승인 때와 지금의 작업지시 번호를 적는다`() {
                // given
                val now = APPROVED.copy(waitingAssemblies = listOf(WaitingAssemblyDto("D", "as01", DAY.plusDays(1))))

                // when & then
                assertThat(ChangeDriftCalculator.driftOf(APPROVED, now))
                    .isEqualTo("승인 때와 기다리게 되는 조립이 다릅니다: [] → [D]")
            }

            @Test
            fun `자리와 조립이 함께 바뀌면 둘을 모두 적는다`() {
                // given
                val now = APPROVED.copy(
                    to = PLACE.copy(startAt = DAY.atTime(20, 30), endAt = DAY.plusDays(1).atTime(0, 40)),
                    waitingAssemblies = listOf(WaitingAssemblyDto("D", "as01", DAY.plusDays(1))),
                )

                // when & then
                assertThat(ChangeDriftCalculator.driftOf(APPROVED, now)).isEqualTo(
                    "승인 때와 자리가 다릅니다: eq05 2026-11-24T19:00 ~ 2026-11-24T23:10 → eq05 2026-11-24T20:30 ~ 2026-11-25T00:40, " +
                        "승인 때와 기다리게 되는 조립이 다릅니다: [] → [D]",
                )
            }
        }
    }

    companion object {
        private val DAY: LocalDate = LocalDate.of(2026, 11, 24)
        private val PLACE = WorkOrderPlaceDto(5, "eq05", DAY, DAY.atTime(19, 0), DAY.atTime(23, 10))
        private val APPROVED = WorkOrderChangePreviewDto(
            workOrderId = 100,
            workOrderNo = "B",
            from = WorkOrderPlaceDto(3, "eq03", DAY, DAY.atTime(8, 0), DAY.atTime(11, 20)),
            to = PLACE,
            needsSetup = false,
            waitingAssemblies = emptyList(),
            setupAddedWorkOrders = emptyList(),
            orderNo = "SO-1",
            lineNo = 1,
            dueDate = LocalDate.of(2026, 11, 27),
            dueAtRisk = false,
        )
    }
}
