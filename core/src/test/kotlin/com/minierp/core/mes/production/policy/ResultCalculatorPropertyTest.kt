package com.minierp.core.mes.production.policy

import com.minierp.core.mes.production.dto.internal.ShiftCycleCountDto
import com.minierp.core.mes.production.dto.internal.ShiftResultDto
import com.minierp.core.mes.quality.dto.internal.ShiftDefectQtyDto
import io.kotest.common.ExperimentalKotest
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import kotlin.random.Random

/**
 * 실적의 계산이 어떤 입력에서도 지켜야 하는 규칙을 무작위 입력으로 확인한다. 고른 예는 ResultCalculatorUnitTest 에 있다.
 * 실패하면 kotest 가 그 시드를 알려 준다. 시드를 PropTestConfig(seed = …) 에 넣으면 같은 입력이 다시 나온다.
 */
class ResultCalculatorPropertyTest {

    @Nested
    @DisplayName("calculate - 교대마다 센 사이클과 불량에서 실적을 계산한다")
    inner class Calculate {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `만든 수량은 사이클 수에 칸 수를 곱한 것이고 양품은 0 과 만든 수량 사이에 있다`() = check { input, results ->
                // given: 무작위 입력은 inputs 가 만든다. when: check 가 계산한다
                // then
                results.forEach {
                    assertThat(it.producedQty).isEqualTo(it.cycleCount * input.cavityCount)
                    assertThat(it.goodQty).isBetween(0L, it.producedQty)
                }
            }

            @Test
            fun `찍은 교대마다 한 줄이 찍힌 순서로 나온다`() = check { input, results ->
                // given: 무작위 입력은 inputs 가 만든다. when: check 가 계산한다
                // then
                assertThat(results.map { it.shiftId }).isEqualTo(input.cycles.sortedBy { it.lastOccurredAt }.map { it.shiftId })
            }

            @Test
            fun `들어온 불량은 하나도 빠지거나 늘지 않고 어느 교대엔가 들어간다`() = check { input, results ->
                // given: 무작위 입력은 inputs 가 만든다. when: check 가 계산한다
                // then
                assertThat(results.sumOf { it.defectQty }).isEqualTo(input.defects.sumOf { it.defectQty })
            }

            @Test
            fun `양품의 합은 만든 수량의 합에서 불량의 합을 빼고 가장 앞의 교대에서 넘친 불량만큼을 더한 것이다`() = check { input, results ->
                // given: 무작위 입력은 inputs 가 만든다. when: check 가 계산한다
                val producedQty = input.cycles.sumOf { it.cycleCount } * input.cavityCount
                val defectQty = input.defects.sumOf { it.defectQty }
                // 넘친 불량은 사이클이 늦게 들어와 생긴다. 뒤의 교대에서 빼지 않으므로 그만큼 합이 크다(RES-02-8)
                val overflowQty = maxOf(0, results.first().defectQty - results.first().producedQty)

                // then
                assertThat(results.sumOf { it.goodQty }).isEqualTo(producedQty - defectQty + overflowQty)
            }

            @Test
            fun `가장 앞의 교대에서 발견한 불량은 뒤의 교대의 실적을 바꾸지 않는다`() = check { input, results ->
                // given: 무작위 입력에서 가장 앞의 교대에 발견한 불량을 뺀다
                val earliestShiftId = results.first().shiftId
                val withoutEarliestDefects = input.defects.filter { it.shiftId != earliestShiftId }

                // when & then
                assertThat(ResultCalculator.calculate(input.cycles, withoutEarliestDefects, input.cavityCount).drop(1))
                    .isEqualTo(results.drop(1))
            }

            @Test
            fun `가장 앞의 교대가 아니면 불량이 만든 수량을 넘지 않는다`() = check { _, results ->
                // given: 무작위 입력은 inputs 가 만든다. when: check 가 계산한다
                // then: 넘치는 불량은 앞의 교대로 넘긴다. 넘길 곳이 없는 가장 앞의 교대만 넘칠 수 있다
                results.drop(1).forEach { assertThat(it.defectQty).isLessThanOrEqualTo(it.producedQty) }
            }

            @Test
            fun `기록이 들어온 순서가 달라도 결과가 같다`() = check { input, results ->
                // given: 무작위 입력의 기록을 섞는다
                val random = Random(input.shuffleSeed)

                // when & then
                assertThat(ResultCalculator.calculate(input.cycles.shuffled(random), input.defects.shuffled(random), input.cavityCount))
                    .isEqualTo(results)
            }

            @Test
            @OptIn(ExperimentalKotest::class)
            fun `무작위 입력이 결과가 갈리는 경우를 모두 지나간다`() {
                // given: 위의 속성들이 쉬운 입력만 보고 통과하지 않았는지 본다. 같은 입력이 나오게 시드를 고정한다
                val seen = mutableMapOf<String, Int>()

                // when
                runBlocking {
                    checkAll(ITERATIONS, PropTestConfig(seed = COVERAGE_SEED), inputs) { input ->
                        cases(input).forEach { seen.merge(it, 1, Int::plus) }
                    }
                }

                // then: 경우마다 적어도 1% 는 나온다
                assertThat(seen.keys).containsExactlyInAnyOrderElementsOf(CASES)
                assertThat(seen.values).allSatisfy { assertThat(it).isGreaterThanOrEqualTo(ITERATIONS / 100) }
            }
        }
    }

    // 무작위 입력마다 계산하고 속성을 확인한다. 실패하면 kotest 가 입력과 시드를 알려 준다
    private fun check(property: (Input, List<ShiftResultDto>) -> Unit) = runBlocking {
        checkAll(ITERATIONS, inputs) { input ->
            property(input, ResultCalculator.calculate(input.cycles, input.defects, input.cavityCount))
        }
        Unit
    }

    // 입력이 어느 경우에 드는지 입력만으로 가른다. 계산의 결과로 가르면 계산이 틀려도 경우를 맞게 센 것처럼 보인다
    private fun cases(input: Input): List<String> {
        val shifts = input.cycles.sortedBy { it.lastOccurredAt }
        val shiftIds = shifts.map { it.shiftId }
        // 교대를 정하지 못했거나 찍지 않은 교대에 발견한 불량은 마지막으로 찍은 교대의 것이다(RES-02-4, RES-02-5)
        val shiftIdToDefectQty = input.defects
            .groupBy { it.shiftId?.takeIf { shiftId -> shiftId in shiftIds } ?: shiftIds.last() }
            .mapValues { (_, defects) -> defects.sumOf { it.defectQty } }
        val producedQtys = shifts.map { it.cycleCount * input.cavityCount }
        val detectedQtys = shiftIds.map { shiftIdToDefectQty[it] ?: 0L }
        // 뒤의 교대부터 감당하지 못한 불량을 앞의 교대로 넘긴다(RES-02-6)
        val carriedToEarliestQty = (shifts.lastIndex downTo 1).fold(0L) { carriedQty, index ->
            maxOf(0, detectedQtys[index] + carriedQty - producedQtys[index])
        }

        return buildList {
            add(if (shifts.size == 1) "교대 하나" else "교대 여럿")
            if (input.defects.isEmpty()) add("불량 없음")
            if (input.defects.any { it.shiftId == null }) add("교대를 정하지 못한 불량")
            if (input.defects.any { it.shiftId != null && it.shiftId !in shiftIds }) add("찍지 않은 교대의 불량")
            if (shifts.indices.any { detectedQtys[it] > producedQtys[it] }) add("교대가 찍은 것보다 많은 불량")
            if (detectedQtys.sum() > producedQtys.sum()) add("불량이 만든 것보다 많음")
            if (shifts.size > 1 && detectedQtys.first() + carriedToEarliestQty > producedQtys.first()) add("뒤에 교대가 있는데 가장 앞의 교대에서 넘침")
        }
    }

    // 계산에 넣는 것 한 벌. 기록의 순서를 섞을 시드를 함께 둔다
    private data class Input(
        val cycles: List<ShiftCycleCountDto>,
        val defects: List<ShiftDefectQtyDto>,
        val cavityCount: Long,
        val shuffleSeed: Long,
    )

    companion object {
        private const val ITERATIONS = 1_000
        private const val COVERAGE_SEED = 20261130L
        private val CASES = listOf(
            "교대 하나",
            "교대 여럿",
            "불량 없음",
            "교대를 정하지 못한 불량",
            "찍지 않은 교대의 불량",
            "교대가 찍은 것보다 많은 불량",
            "불량이 만든 것보다 많음",
            "뒤에 교대가 있는데 가장 앞의 교대에서 넘침",
        )

        // 교대는 작업지시 하나가 한 작업일에 걸칠 수 있는 만큼이다. 번호는 찍힌 순서와 상관없이 섞는다
        private val SHIFT_IDS = (1L..4L).toList()
        private const val OTHER_SHIFT_ID = 9L
        private val FIRST_CYCLE_AT: LocalDateTime = LocalDateTime.of(2026, 11, 24, 6, 0)

        // 사이클은 적게도 많게도 찍는다. 불량은 교대 하나가 찍은 것을 넘을 수 있을 만큼 크게 둔다
        private val inputs = arbitrary {
            val cavityCount = Arb.long(1L..4L).bind()
            val shiftIds = Arb.list(Arb.element(SHIFT_IDS), 1..4).bind().distinct()
            val cycles = shiftIds.mapIndexed { index, shiftId ->
                // 교대마다 마지막으로 찍힌 시각은 다르다. 교대는 시간이 겹치지 않는다
                ShiftCycleCountDto(shiftId, Arb.long(1L..300L).bind(), FIRST_CYCLE_AT.plusHours(12L * index))
            }
            val defectShiftIds: List<Long?> = shiftIds + OTHER_SHIFT_ID + null
            val defects = List(Arb.int(0..5).bind()) {
                ShiftDefectQtyDto(Arb.element(defectShiftIds).bind(), Arb.long(1L..800L).bind())
            }
            Input(cycles, defects, cavityCount, shuffleSeed = Arb.long(1L..1_000_000L).bind())
        }
    }
}
