package com.minierp.core.mes.quality.policy

import com.minierp.core.mes.quality.domain.DefectBucket
import com.minierp.core.mes.quality.dto.internal.DefectTimelineRowDto
import com.minierp.core.mes.quality.dto.internal.DefectTypeQtyDto
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

/** 매퍼가 칸과 유형마다 낸 줄을 칸으로 묶고 전체의 합을 내는지 확인한다. */
class DefectTimelineAssemblerUnitTest {

    @Nested
    @DisplayName("assemble - 칸과 유형의 줄을 칸으로 묶고 전체를 더한다")
    inner class Assemble {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `1시간 칸이면 칸마다 합과 초기허용불량을 더하고 유형은 많은 순서로 놓으며 교대는 비운다`() {
                // given: 10시 칸에 SHORT 3 과 BURR 20, 11시 칸은 비었다
                val rows = listOf(
                    DefectTimelineRowDto(at(10), "SHORT", 3, 0),
                    DefectTimelineRowDto(at(10), "BURR", 20, 0),
                    DefectTimelineRowDto(at(11), null, 0, 0),
                )

                // when
                val timeline = DefectTimelineAssembler.assemble(rows, DefectBucket.HOUR)

                // then
                val ten = timeline.buckets[0]
                assertThat(ten.start).isEqualTo(at(10))
                assertThat(ten.end).isEqualTo(at(11))
                assertThat(ten.shift).isNull()
                assertThat(ten.defectQty).isEqualTo(23)
                assertThat(ten.byType).containsExactly(DefectTypeQtyDto("BURR", 20), DefectTypeQtyDto("SHORT", 3))
                val eleven = timeline.buckets[1]
                assertThat(eleven.defectQty).isZero()
                assertThat(eleven.byType).isEmpty()
            }

            @Test
            fun `교대 칸이면 06시 칸은 주간, 18시 칸은 야간이다`() {
                // given
                val rows = listOf(
                    DefectTimelineRowDto(at(6), null, 0, 0),
                    DefectTimelineRowDto(at(18), null, 0, 0),
                )

                // when
                val timeline = DefectTimelineAssembler.assemble(rows, DefectBucket.SHIFT)

                // then
                assertThat(timeline.buckets.map { Triple(it.start, it.end, it.shift) }).containsExactly(
                    Triple(at(6), at(18), "DAY"),
                    Triple(at(18), LocalDateTime.of(2026, 11, 25, 6, 0), "NIGHT"),
                )
            }

            @Test
            fun `전체는 모든 칸의 합이고 유형도 칸을 건너 더한 뒤 많은 순서, 같으면 코드 순서로 놓는다`() {
                // given: STARTUP 은 초기허용불량이다
                val rows = listOf(
                    DefectTimelineRowDto(at(8), "STARTUP", 2, 2),
                    DefectTimelineRowDto(at(10), "SHORT", 3, 0),
                    DefectTimelineRowDto(at(10), "BURR", 1, 0),
                    DefectTimelineRowDto(at(13), "BURR", 1, 0),
                )

                // when
                val total = DefectTimelineAssembler.assemble(rows, DefectBucket.HOUR).total

                // then
                assertThat(total.defectQty).isEqualTo(7)
                assertThat(total.startupScrapQty).isEqualTo(2)
                assertThat(total.byType).containsExactly(
                    DefectTypeQtyDto("SHORT", 3),
                    DefectTypeQtyDto("BURR", 2),
                    DefectTypeQtyDto("STARTUP", 2),
                )
            }

            @Test
            fun `칸이 빈 줄은 칸의 상한을 넘겨 찾은 불량이라 칸에 넣지 않고 전체와 칸 밖의 불량 수에 더한다`() {
                // given: 10시 칸에 SHORT 3, 상한을 넘겨 찾은 BURR 4
                val rows = listOf(
                    DefectTimelineRowDto(at(10), "SHORT", 3, 0),
                    DefectTimelineRowDto(null, "BURR", 4, 0),
                )

                // when
                val timeline = DefectTimelineAssembler.assemble(rows, DefectBucket.HOUR)

                // then: DTL-04
                assertThat(timeline.buckets.map { it.start }).containsExactly(at(10))
                assertThat(timeline.total.defectQty).isEqualTo(7)
                assertThat(timeline.total.beyondBucketsDefectQty).isEqualTo(4)
                assertThat(timeline.total.byType).containsExactly(DefectTypeQtyDto("BURR", 4), DefectTypeQtyDto("SHORT", 3))
            }

            @Test
            fun `줄이 없으면 칸도 없고 전체는 0 이다`() {
                // given: 따로 준비할 것이 없다

                // when
                val timeline = DefectTimelineAssembler.assemble(emptyList(), DefectBucket.HOUR)

                // then
                assertThat(timeline.buckets).isEmpty()
                assertThat(timeline.total.defectQty).isZero()
                assertThat(timeline.total.byType).isEmpty()
            }
        }
    }

    companion object {
        private fun at(hour: Int): LocalDateTime = LocalDateTime.of(2026, 11, 24, hour, 0)
    }
}
