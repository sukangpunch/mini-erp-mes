package com.minierp.core.mes.production.policy

import com.minierp.core.mes.production.domain.ProcessValue
import com.minierp.core.mes.production.dto.internal.ProcessStatDto
import com.minierp.core.mes.production.dto.internal.ProcessTrendRowDto
import com.minierp.core.mes.quality.domain.DefectBucket
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDateTime

/** 매퍼가 사이클이 있는 칸과 기간 전체만 낸 줄을 빈 칸까지 채우고 고른 공정값만 담는지 확인한다(PTR-04, PTR-07). */
class ProcessTrendAssemblerUnitTest {

    @Nested
    @DisplayName("assemble - 칸을 채우고 고른 공정값만 담는다")
    inner class Assemble {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `사이클이 없는 칸은 사이클 0 과 빈 값으로 채워 기간의 모든 칸을 시각 순서로 낸다`() {
                // given: 10시 칸과 전체만 있다
                val rows = listOf(row(at(1, 10), 3, "55"), row(null, 3, "55"))

                // when
                val trend = ProcessTrendAssembler.assemble(rows, DAY_START, DAY_END, DefectBucket.HOUR, listOf(ProcessValue.MOLD_TEMP))

                // then
                assertThat(trend.buckets).hasSize(24)
                assertThat(trend.buckets.first().start).isEqualTo(at(1, 6))
                assertThat(trend.buckets.last().end).isEqualTo(DAY_END)
                val ten = trend.buckets[4]
                assertThat(ten.start).isEqualTo(at(1, 10))
                assertThat(ten.end).isEqualTo(at(1, 11))
                assertThat(ten.shift).isNull()
                assertThat(ten.cycleCount).isEqualTo(3)
                assertThat(ten.values.getValue(ProcessValue.MOLD_TEMP).avg).isEqualByComparingTo("55")
                val empty = trend.buckets[0]
                assertThat(empty.cycleCount).isZero()
                assertThat(empty.values).containsExactlyEntriesOf(mapOf(ProcessValue.MOLD_TEMP to ProcessStatDto(null, null, null)))
                assertThat(trend.total.cycleCount).isEqualTo(3)
            }

            @Test
            fun `교대 칸은 06시에 시작하는 칸이 주간이고 18시에 시작하는 칸이 야간이다`() {
                // given: 사이클이 없다
                val rows = emptyList<ProcessTrendRowDto>()

                // when
                val trend = ProcessTrendAssembler.assemble(rows, DAY_START, DAY_START.plusDays(2), DefectBucket.SHIFT, listOf(ProcessValue.MOLD_TEMP))

                // then
                assertThat(trend.buckets.map { it.start to it.shift }).containsExactly(
                    at(1, 6) to "DAY",
                    at(1, 18) to "NIGHT",
                    at(2, 6) to "DAY",
                    at(2, 18) to "NIGHT",
                )
            }

            @Test
            fun `고른 공정값만 정해진 순서로 담고 칸과 전체가 같은 공정값을 담는다`() {
                // given: 에이전트가 사출 압력, 금형 온도의 순서로 골랐다
                val rows = listOf(row(at(1, 10), 3, "55"), row(null, 3, "55"))

                // when
                val trend = ProcessTrendAssembler.assemble(
                    rows, DAY_START, DAY_END, DefectBucket.HOUR, listOf(ProcessValue.INJECTION_PRESSURE, ProcessValue.MOLD_TEMP),
                )

                // then: 사출 압력은 이 줄에 없어 비어 있다
                assertThat(trend.buckets[4].values.keys).containsExactly(ProcessValue.MOLD_TEMP, ProcessValue.INJECTION_PRESSURE)
                assertThat(trend.buckets[4].values.getValue(ProcessValue.INJECTION_PRESSURE)).isEqualTo(ProcessStatDto(null, null, null))
                assertThat(trend.total.values.keys).containsExactly(ProcessValue.MOLD_TEMP, ProcessValue.INJECTION_PRESSURE)
                assertThat(trend.total.values.getValue(ProcessValue.MOLD_TEMP)).isEqualTo(stat("55"))
            }

            @Test
            fun `공정값을 고르지 않으면 여덟을 모두 담는다`() {
                // given: 사이클이 없다
                val rows = emptyList<ProcessTrendRowDto>()

                // when
                val trend = ProcessTrendAssembler.assemble(rows, DAY_START, DAY_END, DefectBucket.HOUR, emptyList())

                // then
                assertThat(trend.buckets[0].values.keys).containsExactly(*ProcessValue.entries.toTypedArray())
            }

            @Test
            fun `사이클이 하나도 없으면 전체는 사이클 0 이고 공정값은 비어 있다`() {
                // given: 매퍼가 아무 줄도 내지 않았다
                val rows = emptyList<ProcessTrendRowDto>()

                // when
                val trend = ProcessTrendAssembler.assemble(rows, DAY_START, DAY_END, DefectBucket.HOUR, listOf(ProcessValue.CUSHION))

                // then
                assertThat(trend.total.cycleCount).isZero()
                assertThat(trend.total.values).containsExactlyEntriesOf(mapOf(ProcessValue.CUSHION to ProcessStatDto(null, null, null)))
                assertThat(trend.buckets).allSatisfy { assertThat(it.cycleCount).isZero() }
            }

            @Test
            fun `여덟 공정값을 줄의 맞는 칸에서 꺼낸다`() {
                // given: 공정값마다 평균을 다르게 둔 줄
                val numbered = ProcessTrendRowDto(
                    at(1, 6), 1,
                    n(1), n(1), n(1), n(2), n(2), n(2), n(3), n(3), n(3), n(4), n(4), n(4),
                    n(5), n(5), n(5), n(6), n(6), n(6), n(7), n(7), n(7), n(8), n(8), n(8),
                )

                // when
                val trend = ProcessTrendAssembler.assemble(listOf(numbered), DAY_START, DAY_END, DefectBucket.HOUR, emptyList())

                // then
                assertThat(trend.buckets[0].values.mapValues { it.value.avg?.toInt() }).containsExactlyEntriesOf(
                    ProcessValue.entries.associateWith { it.ordinal + 1 },
                )
            }
        }
    }

    // 금형 온도만 값이 있는 줄. 평균, 최소, 최대가 모두 moldTemp 다
    private fun row(
        bucketStart: LocalDateTime?,
        cycleCount: Long,
        moldTemp: String,
    ): ProcessTrendRowDto {
        val value = BigDecimal(moldTemp)
        return ProcessTrendRowDto(
            bucketStart, cycleCount,
            null, null, null, null, null, null,
            value, value, value,
            null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
        )
    }

    private fun stat(value: String) = ProcessStatDto(BigDecimal(value), BigDecimal(value), BigDecimal(value))

    private fun n(value: Int) = BigDecimal(value)

    companion object {
        private val DAY_START: LocalDateTime = at(1, 6)
        private val DAY_END: LocalDateTime = at(2, 6)

        private fun at(
            dayOfMonth: Int,
            hour: Int,
        ): LocalDateTime = LocalDateTime.of(2026, 12, dayOfMonth, hour, 0)
    }
}
