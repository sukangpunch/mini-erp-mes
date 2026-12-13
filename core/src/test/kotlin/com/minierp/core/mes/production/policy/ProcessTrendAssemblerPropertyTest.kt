package com.minierp.core.mes.production.policy

import com.minierp.core.mes.production.domain.ProcessValue
import com.minierp.core.mes.production.dto.internal.ProcessStatDto
import com.minierp.core.mes.production.dto.internal.ProcessTrendRowDto
import com.minierp.core.mes.quality.domain.DefectBucket
import io.kotest.common.ExperimentalKotest
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.boolean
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
import java.math.BigDecimal
import java.time.LocalDateTime

/**
 * 어떤 기간과 칸 크기, 공정값 선택에서도 칸이 끊기지 않고 고른 공정값만 담는지 무작위로 확인한다(PTR-02, PTR-04, PTR-07).
 * 고른 예는 ProcessTrendAssemblerUnitTest 에 있다.
 * 실패하면 kotest 가 그 시드를 알려 준다. 시드를 PropTestConfig(seed = …) 에 넣으면 같은 입력이 다시 나온다.
 */
class ProcessTrendAssemblerPropertyTest {

    @Nested
    @DisplayName("assemble - 칸을 채우고 고른 공정값만 담는다")
    inner class Assemble {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `칸은 기간의 처음부터 끝까지 끊기지 않고 칸 크기만큼씩 이어진다`() = check { input ->
                // given: 무작위의 입력은 inputs 가 만든다

                // when
                val trend = assemble(input)

                // then
                val bucketCount = input.days * 24 / input.bucket.hours
                assertThat(trend.buckets).hasSize(bucketCount)
                assertThat(trend.buckets.first().start).isEqualTo(DAY_START)
                assertThat(trend.buckets.last().end).isEqualTo(DAY_START.plusDays(input.days.toLong()))
                trend.buckets.zipWithNext().forEach { (bucket, next) ->
                    assertThat(bucket.end).isEqualTo(next.start)
                    assertThat(next.start).isEqualTo(bucket.start.plusHours(input.bucket.hours.toLong()))
                }
                trend.buckets.forEach { bucket ->
                    val expectedShift = when (input.bucket) {
                        DefectBucket.HOUR -> null
                        DefectBucket.SHIFT -> if (bucket.start.hour == 6) "DAY" else "NIGHT"
                    }
                    assertThat(bucket.shift).isEqualTo(expectedShift)
                }
            }

            @Test
            fun `칸과 전체는 고른 공정값만 정해진 순서로 담고 고르지 않으면 여덟을 모두 담는다`() = check { input ->
                // given: 무작위의 입력은 inputs 가 만든다. 같은 공정값을 두 번 고르거나 순서를 바꿔 골라도 된다

                // when
                val trend = assemble(input)

                // then
                val chosen = input.values.ifEmpty { ProcessValue.entries }.distinct().sortedBy { it.ordinal }
                trend.buckets.forEach { bucket -> assertThat(bucket.values.keys).containsExactlyElementsOf(chosen) }
                assertThat(trend.total.values.keys).containsExactlyElementsOf(chosen)
            }

            @Test
            fun `칸의 사이클 수는 그 칸의 줄과 같고 줄이 없는 칸은 0 과 빈 값이며 전체는 전체 줄을 따른다`() = check { input ->
                // given: 무작위의 입력은 inputs 가 만든다

                // when
                val trend = assemble(input)

                // then
                val rowByStart = input.rows.filter { it.bucketStart != null }.associateBy { it.bucketStart }
                trend.buckets.forEach { bucket ->
                    val row = rowByStart[bucket.start]
                    assertThat(bucket.cycleCount).isEqualTo(row?.cycleCount ?: 0)
                    if (row == null) {
                        assertThat(bucket.values.values).allSatisfy { assertThat(it).isEqualTo(EMPTY_STAT) }
                    }
                }
                assertThat(trend.buckets.sumOf { it.cycleCount })
                    .isEqualTo(input.rows.filter { it.bucketStart != null }.sumOf { it.cycleCount })
                val totalRow = input.rows.firstOrNull { it.bucketStart == null }
                assertThat(trend.total.cycleCount).isEqualTo(totalRow?.cycleCount ?: 0)
                if (totalRow == null) {
                    assertThat(trend.total.values.values).allSatisfy { assertThat(it).isEqualTo(EMPTY_STAT) }
                }
            }

            @Test
            @OptIn(ExperimentalKotest::class)
            fun `무작위 입력이 두 칸 크기, 빈 선택, 겹친 선택, 빈 줄, 전체 줄 없음을 모두 지나간다`() {
                // given: 위의 속성들이 쉬운 입력만 보고 통과하지 않았는지 본다. 같은 입력이 나오게 시드를 고정한다
                val seen = mutableMapOf<String, Int>()

                // when
                runBlocking {
                    checkAll(ITERATIONS, PropTestConfig(seed = COVERAGE_SEED), inputs) { input ->
                        seen.merge(input.bucket.name, 1, Int::plus)
                        if (input.values.isEmpty()) seen.merge("빈 선택", 1, Int::plus)
                        if (input.values.size != input.values.distinct().size) seen.merge("겹친 선택", 1, Int::plus)
                        if (input.rows.none { it.bucketStart != null }) seen.merge("빈 줄", 1, Int::plus)
                        if (input.rows.none { it.bucketStart == null }) seen.merge("전체 줄 없음", 1, Int::plus)
                    }
                }

                // then: 경우마다 적어도 1% 는 나온다
                assertThat(seen.keys).containsExactlyInAnyOrder("HOUR", "SHIFT", "빈 선택", "겹친 선택", "빈 줄", "전체 줄 없음")
                assertThat(seen.values).allSatisfy { assertThat(it).isGreaterThanOrEqualTo(ITERATIONS / 100) }
            }
        }
    }

    private fun assemble(input: Input) = ProcessTrendAssembler.assemble(
        input.rows,
        DAY_START,
        DAY_START.plusDays(input.days.toLong()),
        input.bucket,
        input.values,
    )

    private fun check(property: (Input) -> Unit) = runBlocking {
        checkAll(ITERATIONS, inputs) { property(it) }
        Unit
    }

    private data class Input(
        val bucket: DefectBucket,
        val days: Int,
        val values: List<ProcessValue>,
        val rows: List<ProcessTrendRowDto>,
    )

    companion object {
        private const val ITERATIONS = 1_000
        private const val COVERAGE_SEED = 20261213L
        private val DAY_START: LocalDateTime = LocalDateTime.of(2026, 12, 1, 6, 0)
        private val EMPTY_STAT = ProcessStatDto(null, null, null)

        // 매퍼가 내는 모양을 따른다. 사이클이 있는 칸마다 한 줄, 기간 전체는 칸이 빈 줄 하나로 낸다
        private val inputs = arbitrary {
            val bucket = Arb.element(DefectBucket.entries.toList()).bind()
            val days = Arb.int(1..7).bind()
            val values = Arb.list(Arb.element(ProcessValue.entries.toList()), 0..12).bind()
            val bucketCount = days * 24 / bucket.hours
            val offsets = Arb.list(Arb.int(0 until bucketCount), 0..20).bind().distinct()
            val rows = offsets.map { offset ->
                row(DAY_START.plusHours(offset.toLong() * bucket.hours), Arb.long(1L..1_000L).bind())
            }
            val withTotal = if (Arb.boolean().bind()) {
                rows + row(null, rows.sumOf { it.cycleCount })
            } else {
                rows
            }
            Input(bucket, days, values, withTotal)
        }

        // 금형 온도만 값이 있는 줄. 평균, 최소, 최대가 모두 같다
        private fun row(
            bucketStart: LocalDateTime?,
            cycleCount: Long,
        ): ProcessTrendRowDto {
            val value = BigDecimal(cycleCount)
            return ProcessTrendRowDto(
                bucketStart, cycleCount,
                null, null, null, null, null, null,
                value, value, value,
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
            )
        }
    }
}
