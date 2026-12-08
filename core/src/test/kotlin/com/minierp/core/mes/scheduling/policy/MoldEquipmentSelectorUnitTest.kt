package com.minierp.core.mes.scheduling.policy

import com.minierp.core.mes.scheduling.dto.internal.MoldEquipmentCandidateDto
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDateTime

/** 금형과 설비의 조합을 고르는 순서를 확인한다. 시나리오 PLAN-04 를 옮겼다. */
class MoldEquipmentSelectorUnitTest {

    @Nested
    @DisplayName("earliestStart - 조합이 시작할 수 있는 가장 이른 시각을 구한다")
    inner class EarliestStart {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `설비도 금형도 비어 있으면 계획한 다음 근무일의 06시다`() {
                // given: 둘 다 잡힌 작업이 없다

                // when
                val start = MoldEquipmentSelector.earliestStart(TUE_06, equipmentFreeAt = null, moldFreeAt = null)

                // then
                assertThat(start).isEqualTo(TUE_06)
            }

            @Test
            fun `설비가 늦게 비면 설비가 비는 때다`() {
                // given: 설비의 마지막 작업이 화요일 18시에 끝난다

                // when
                val start = MoldEquipmentSelector.earliestStart(TUE_06, equipmentFreeAt = TUE_06.plusHours(12), moldFreeAt = null)

                // then
                assertThat(start).isEqualTo(TUE_06.plusHours(12))
            }

            @Test
            fun `금형이 다른 설비에 묶여 있으면 금형이 비는 때다`() {
                // given: 설비는 09시에 비지만 금형은 12시까지 다른 설비에서 쓰인다

                // when
                val start = MoldEquipmentSelector.earliestStart(TUE_06, equipmentFreeAt = TUE_06.plusHours(3), moldFreeAt = TUE_06.plusHours(6))

                // then
                assertThat(start).isEqualTo(TUE_06.plusHours(6))
            }

            @Test
            fun `마지막 작업이 이미 끝났으면 계획한 다음 근무일의 06시다`() {
                // given: 설비의 마지막 작업이 어제 끝났다

                // when
                val start = MoldEquipmentSelector.earliestStart(TUE_06, equipmentFreeAt = TUE_06.minusHours(20), moldFreeAt = null)

                // then: 계획한 날에는 작업지시를 넣지 않는다
                assertThat(start).isEqualTo(TUE_06)
            }
        }
    }

    @Nested
    @DisplayName("select - 조합 가운데 하나를 고른다")
    inner class Select {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `더 일찍 시작할 수 있는 조합을 고른다`() {
                // given: eq03 은 18시에 비고 eq05 는 06시부터 된다. 다른 것은 eq03 이 낫다
                val later = candidate("M-01", "eq03", startAt = TUE_06.plusHours(12), needsSetup = false, cycleTimeSec = "40")
                val earlier = candidate("M-01", "eq05", startAt = TUE_06, needsSetup = true, cycleTimeSec = "50")

                // when
                val selected = MoldEquipmentSelector.select(listOf(later, earlier))

                // then
                assertThat(selected).isEqualTo(earlier)
            }

            @Test
            fun `시작이 같으면 셋업이 없는 조합을 고른다`() {
                // given: 둘 다 12시에 시작할 수 있다. eq05 에는 같은 금형이 올라가 있다
                val withSetup = candidate("M-01", "eq03", startAt = TUE_06.plusHours(6), needsSetup = true)
                val withoutSetup = candidate("M-01", "eq05", startAt = TUE_06.plusHours(6), needsSetup = false)

                // when
                val selected = MoldEquipmentSelector.select(listOf(withSetup, withoutSetup))

                // then
                assertThat(selected).isEqualTo(withoutSetup)
            }

            @Test
            fun `시작과 셋업이 같으면 예상 수율이 높은 금형을 고른다`() {
                // given
                val lowYield = candidate("M-01", "eq03", expectedYield = "0.95")
                val highYield = candidate("M-02", "eq03", expectedYield = "0.98")

                // when
                val selected = MoldEquipmentSelector.select(listOf(lowYield, highYield))

                // then
                assertThat(selected).isEqualTo(highYield)
            }

            @Test
            fun `수율도 같으면 사이클 타임이 짧은 조합을 고른다`() {
                // given
                val slow = candidate("M-01", "eq03", cycleTimeSec = "50")
                val fast = candidate("M-01", "eq05", cycleTimeSec = "45")

                // when
                val selected = MoldEquipmentSelector.select(listOf(slow, fast))

                // then
                assertThat(selected).isEqualTo(fast)
            }

            @Test
            fun `끝까지 같으면 금형 코드가 앞선 것을, 그것도 같으면 설비 코드가 앞선 것을 고른다`() {
                // given: 넣는 순서를 섞는다
                val candidates = listOf(candidate("M-02", "eq03"), candidate("M-01", "eq05"), candidate("M-01", "eq03"))

                // when
                val selected = MoldEquipmentSelector.select(candidates)

                // then: 같은 입력에는 언제나 같은 조합이 나온다
                assertThat(selected).isEqualTo(candidate("M-01", "eq03"))
            }

            @Test
            fun `수율보다 시작 시각이 먼저다`() {
                // given: 수율이 낮은 금형이 먼저 빈다
                val earlyLowYield = candidate("M-02", "eq03", startAt = TUE_06, expectedYield = "0.95")
                val lateHighYield = candidate("M-01", "eq03", startAt = TUE_06.plusHours(12), expectedYield = "0.98")

                // when
                val selected = MoldEquipmentSelector.select(listOf(lateHighYield, earlyLowYield))

                // then: 수율이 높은 금형이 빌 때까지 기다리지 않는다
                assertThat(selected).isEqualTo(earlyLowYield)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `조합이 하나도 없으면 고르지 못한다`() {
                // given: 쓸 수 있는 금형이 없거나 올릴 설비가 없다

                // when
                val selected = MoldEquipmentSelector.select(emptyList())

                // then
                assertThat(selected).isNull()
            }
        }
    }

    private fun candidate(
        moldCode: String,
        equipmentCode: String,
        startAt: LocalDateTime = TUE_06,
        needsSetup: Boolean = true,
        expectedYield: String = "0.98",
        cycleTimeSec: String = "45",
    ) = MoldEquipmentCandidateDto(moldCode, equipmentCode, startAt, needsSetup, BigDecimal(expectedYield), BigDecimal(cycleTimeSec))

    companion object {
        // 계획한 다음 근무일(11-24 화요일)의 06시
        private val TUE_06: LocalDateTime = LocalDateTime.of(2026, 11, 24, 6, 0)
    }
}
