package com.minierp.core.mes.quality.policy

import com.minierp.core.mes.quality.domain.DefectBucket
import com.minierp.core.mes.quality.dto.internal.DefectTimelineRowDto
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

/**
 * 칸으로 묶어도 불량이 사라지거나 두 번 세지지 않는지 무작위로 확인한다(DTL-04, DTL-07). 고른 예는 DefectTimelineAssemblerUnitTest 에 있다.
 * 실패하면 kotest 가 그 시드를 알려 준다. 시드를 PropTestConfig(seed = …) 에 넣으면 같은 입력이 다시 나온다.
 */
class DefectTimelineAssemblerPropertyTest {

    @Nested
    @DisplayName("assemble - 칸과 유형의 줄을 칸으로 묶고 전체를 더한다")
    inner class Assemble {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `전체의 불량은 칸들의 합과 칸 밖의 불량을 더한 것이고 넣은 줄의 합과 같다`() = check { rows ->
                // given: 무작위의 줄은 rowLists 가 만든다

                // when
                val timeline = DefectTimelineAssembler.assemble(rows, DefectBucket.HOUR)

                // then
                val inputQty = rows.sumOf { it.defectQty }
                assertThat(timeline.total.defectQty).isEqualTo(inputQty)
                assertThat(timeline.buckets.sumOf { it.defectQty } + timeline.total.beyondBucketsDefectQty).isEqualTo(inputQty)
                assertThat(timeline.total.byType.sumOf { it.defectQty }).isEqualTo(inputQty)
            }

            @Test
            fun `초기허용불량은 칸마다 그 칸의 줄의 합이고 전체는 넣은 줄의 합이다`() = check { rows ->
                // given: 무작위의 줄은 rowLists 가 만든다

                // when
                val timeline = DefectTimelineAssembler.assemble(rows, DefectBucket.HOUR)

                // then
                assertThat(timeline.total.startupScrapQty).isEqualTo(rows.sumOf { it.startupScrapQty })
                assertThat(timeline.buckets).allSatisfy { bucket ->
                    assertThat(bucket.startupScrapQty).isEqualTo(rows.filter { it.bucketStart == bucket.start }.sumOf { it.startupScrapQty })
                }
            }

            @Test
            @OptIn(ExperimentalKotest::class)
            fun `무작위 입력이 칸 밖의 불량, 빈 칸, 초기허용불량을 모두 지나간다`() {
                // given: 위의 속성들이 쉬운 입력만 보고 통과하지 않았는지 본다. 같은 입력이 나오게 시드를 고정한다
                val seen = mutableMapOf<String, Int>()

                // when
                runBlocking {
                    checkAll(ITERATIONS, PropTestConfig(seed = COVERAGE_SEED), rowLists) { rows ->
                        if (rows.any { it.bucketStart == null }) seen.merge("칸 밖의 불량", 1, Int::plus)
                        if (rows.any { it.defectTypeCode == null }) seen.merge("빈 칸", 1, Int::plus)
                        if (rows.any { it.startupScrapQty > 0 }) seen.merge("초기허용불량", 1, Int::plus)
                    }
                }

                // then: 경우마다 적어도 1% 는 나온다
                assertThat(seen.keys).containsExactlyInAnyOrder("칸 밖의 불량", "빈 칸", "초기허용불량")
                assertThat(seen.values).allSatisfy { assertThat(it).isGreaterThanOrEqualTo(ITERATIONS / 100) }
            }
        }
    }

    private fun check(property: (List<DefectTimelineRowDto>) -> Unit) = runBlocking {
        checkAll(ITERATIONS, rowLists) { property(it) }
        Unit
    }

    companion object {
        private const val ITERATIONS = 1_000
        private const val COVERAGE_SEED = 20261212L
        private val DAY_START: LocalDateTime = LocalDateTime.of(2026, 11, 24, 6, 0)
        private val TYPES = listOf("SHORT", "BURR", STARTUP)
        private const val STARTUP = "STARTUP"

        // 매퍼가 내는 모양을 따른다. 빈 칸은 유형이 없고 0 이며, 칸 밖의 줄은 칸이 없고 유형과 수가 있다
        private val rows = arbitrary {
            when (Arb.int(0..4).bind()) {
                0 -> DefectTimelineRowDto(DAY_START.plusHours(Arb.long(0L..5L).bind()), null, 0, 0)
                1 -> rowOf(null, Arb.element(TYPES).bind(), Arb.long(1L..1_000L).bind())
                else -> rowOf(DAY_START.plusHours(Arb.long(0L..5L).bind()), Arb.element(TYPES).bind(), Arb.long(1L..1_000L).bind())
            }
        }
        private val rowLists = Arb.list(rows, 0..20)

        private fun rowOf(
            bucketStart: LocalDateTime?,
            defectTypeCode: String,
            defectQty: Long,
        ) = DefectTimelineRowDto(bucketStart, defectTypeCode, defectQty, if (defectTypeCode == STARTUP) defectQty else 0)
    }
}
