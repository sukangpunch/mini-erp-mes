package com.minierp.core.mes.quality.service

import com.minierp.core.mes.quality.domain.DefectBucket
import com.minierp.core.mes.quality.domain.DefectGroupBy
import com.minierp.core.mes.quality.dto.internal.DefectSummaryRowDto
import com.minierp.core.mes.quality.dto.internal.DefectTimelineRowDto
import com.minierp.core.mes.quality.dto.internal.ShiftDefectQtyDto
import com.minierp.core.mes.quality.mapper.DefectRecordMapper
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

/** 불량 기록 서비스의 로직을 매퍼 없이 확인한다. SQL 은 DefectRecordMapperTest 가 본다. */
class DefectRecordServiceUnitTest {

    private val defectRecordMapper = mockk<DefectRecordMapper>()
    private val defectRecordService = DefectRecordService(defectRecordMapper)

    @Nested
    @DisplayName("summarize - 작업일의 범위에서 묶음마다의 불량률과 합계를 낸다")
    inner class Summarize {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `설비로 묶으면 불량률이 높은 순서로 놓고 같은 범위의 합계를 함께 준다`() {
                // given: eq03 은 7%, eq05 는 20%, 아직 실적이 없는 eq07 은 불량률이 비어 있다
                every { defectRecordMapper.findDefectSummary(DAY_24, DAY_24, DefectGroupBy.EQUIPMENT, 3, null) } returns listOf(
                    DefectSummaryRowDto("eq03", "3호기", 1000, 70, 20, BigDecimal("50")),
                    DefectSummaryRowDto("eq07", "7호기", 0, 2, 0, BigDecimal.ZERO),
                    DefectSummaryRowDto("eq05", "5호기", 200, 40, 0, BigDecimal("20")),
                )
                every { defectRecordMapper.findDefectSummary(DAY_24, DAY_24, null, 3, null) } returns listOf(
                    DefectSummaryRowDto("TOTAL", "합계", 1200, 112, 20, BigDecimal("70")),
                )

                // when
                val summary = defectRecordService.summarize(DAY_24, DAY_24, DefectGroupBy.EQUIPMENT, 3, null)

                // then
                assertThat(summary.lines.map { it.groupKey }).containsExactly("eq05", "eq03", "eq07")
                assertThat(summary.lines[0].rateGap).isEqualByComparingTo("0.1000")
                assertThat(summary.total.defectRate).isEqualByComparingTo("0.0933")
            }

            @Test
            fun `불량 유형으로 묶으면 불량 수량이 많은 순서로 놓는다`() {
                // given
                every { defectRecordMapper.findDefectSummary(DAY_24, DAY_24, DefectGroupBy.DEFECT_TYPE, null, null) } returns listOf(
                    DefectSummaryRowDto("STARTUP", "초기허용불량", 1200, 20, 20, null),
                    DefectSummaryRowDto("SHORT", "미성형", 1200, 60, 0, null),
                    DefectSummaryRowDto("BURR", "버", 1200, 30, 0, null),
                )
                every { defectRecordMapper.findDefectSummary(DAY_24, DAY_24, null, null, null) } returns listOf(
                    DefectSummaryRowDto("TOTAL", "합계", 1200, 110, 20, BigDecimal("70")),
                )

                // when & then
                assertThat(defectRecordService.summarize(DAY_24, DAY_24, DefectGroupBy.DEFECT_TYPE, null, null).lines.map { it.groupKey })
                    .containsExactly("SHORT", "BURR", "STARTUP")
            }
        }
    }

    @Nested
    @DisplayName("findDefectQtyByShift - 작업지시 하나의 불량 수량을 교대별로 더한다")
    inner class FindDefectQtyByShift {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그 작업일의 06시부터 다음 날 06시 전까지를 그 작업지시의 교대로 본다`() {
                // given: 작업일은 11-24 화요일이다. 그 밖에서 발견한 것은 교대가 비어 온다
                val defects = listOf(ShiftDefectQtyDto(1, 2), ShiftDefectQtyDto(null, 3))
                every {
                    defectRecordMapper.findDefectQtyByShift(7, LocalDateTime.of(2026, 11, 24, 6, 0), LocalDateTime.of(2026, 11, 25, 6, 0))
                } returns defects

                // when & then
                assertThat(defectRecordService.findDefectQtyByShift(7, LocalDate.of(2026, 11, 24))).isEqualTo(defects)
            }
        }
    }

    @Nested
    @DisplayName("timelineOfEquipment - 설비 하나의 작업일 범위를 칸으로 나눠 불량을 센다")
    inner class TimelineOfEquipment {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `시작 작업일의 06시부터 끝 작업일 다음 날의 06시까지를 칸 크기의 시간씩 나눠 읽는다`() {
                // given: 11-24 부터 11-25 까지를 교대 칸으로 본다
                every {
                    defectRecordMapper.findDefectTimeline(LocalDateTime.of(2026, 11, 24, 6, 0), LocalDateTime.of(2026, 11, 26, 6, 0), 12, 62, 5, null)
                } returns listOf(DefectTimelineRowDto(LocalDateTime.of(2026, 11, 24, 18, 0), "SHORT", 4, 0))

                // when
                val timeline = defectRecordService.timelineOfEquipment(5, DAY_24, DAY_24.plusDays(1), DefectBucket.SHIFT)

                // then
                assertThat(timeline.buckets.single().shift).isEqualTo("NIGHT")
                assertThat(timeline.total.defectQty).isEqualTo(4)
            }
        }
    }

    @Nested
    @DisplayName("timelineOfWorkOrder - 작업지시 하나의 불량을 칸으로 나눠 센다")
    inner class TimelineOfWorkOrder {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그 작업지시의 작업일을 범위로 읽는다`() {
                // given: 작업지시 9 의 작업일은 11-24 다. 1시간 칸은 7 작업일(168칸)까지만 늘어난다
                every {
                    defectRecordMapper.findDefectTimeline(LocalDateTime.of(2026, 11, 24, 6, 0), LocalDateTime.of(2026, 11, 25, 6, 0), 1, 168, null, 9)
                } returns listOf(DefectTimelineRowDto(LocalDateTime.of(2026, 11, 25, 6, 0), "SHORT", 5, 0))

                // when
                val timeline = defectRecordService.timelineOfWorkOrder(9, DAY_24, DefectBucket.HOUR)

                // then: 작업일이 끝난 뒤 찾은 불량의 칸도 매퍼가 준 그대로 남는다
                assertThat(timeline.buckets.single().end).isEqualTo(LocalDateTime.of(2026, 11, 25, 7, 0))
            }
        }
    }

    companion object {
        private val DAY_24: LocalDate = LocalDate.of(2026, 11, 24)
    }
}
