package com.minierp.core.mes.production.service

import com.minierp.core.mes.production.domain.CycleLog
import com.minierp.core.mes.production.domain.ProcessValue
import com.minierp.core.mes.production.domain.RecordOutcome
import com.minierp.core.mes.production.dto.internal.ShiftCycleCountDto
import com.minierp.core.mes.production.mapper.CycleLogMapper
import com.minierp.core.mes.quality.domain.DefectBucket
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

/** 사이클 서비스의 로직을 매퍼 없이 확인한다. SQL 은 CycleLogMapperTest 가 본다. */
class CycleLogServiceUnitTest {

    private val cycleLogMapper = mockk<CycleLogMapper>()
    private val cycleLogService = CycleLogService(cycleLogMapper)

    @Nested
    @DisplayName("countByShift - 작업지시 하나의 사이클을 교대별로 센다")
    inner class CountByShift {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그 작업일의 06시부터 다음 날 06시 전까지를 범위로 센다`() {
                // given: 작업일은 11-24 화요일이다
                val counts = listOf(ShiftCycleCountDto(1, 30, LocalDateTime.of(2026, 11, 24, 7, 22)))
                every {
                    cycleLogMapper.countByShift(7, LocalDateTime.of(2026, 11, 24, 6, 0), LocalDateTime.of(2026, 11, 25, 6, 0))
                } returns counts

                // when & then: 작업일 밖의 사이클은 세지 않는다
                assertThat(cycleLogService.countByShift(7, LocalDate.of(2026, 11, 24))).isEqualTo(counts)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `어느 교대에도 들지 않는 사이클이 있으면 멈춘다`() {
                // given: 교대 테이블이 비었거나 하루를 다 덮지 않는다
                every { cycleLogMapper.countByShift(7, any(), any()) } returns listOf(ShiftCycleCountDto(null, 3, LocalDateTime.of(2026, 11, 24, 18, 2)))

                // when & then: 세지 못한 것을 빼고 실적을 적지 않는다. 기준정보가 틀린 것이라 업무 오류가 아니다
                assertThatThrownBy { cycleLogService.countByShift(7, LocalDate.of(2026, 11, 24)) }.isInstanceOf(IllegalStateException::class.java)
            }
        }
    }

    @Nested
    @DisplayName("trendOfEquipment - 설비의 공정값을 작업일의 범위에서 칸마다 본다")
    inner class TrendOfEquipment {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `시작 작업일의 06시부터 끝 작업일 다음 날의 06시 전까지를 칸 크기의 시간으로 읽고 모든 칸을 채운다`() {
                // given: 12-01 부터 12-02 까지의 교대 칸
                every {
                    cycleLogMapper.findProcessTrend(LocalDateTime.of(2026, 12, 1, 6, 0), LocalDateTime.of(2026, 12, 3, 6, 0), 12, 5, null)
                } returns emptyList()

                // when
                val trend = cycleLogService.trendOfEquipment(5, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2), DefectBucket.SHIFT, emptyList())

                // then: 이틀의 주간과 야간
                assertThat(trend.buckets).hasSize(4)
                assertThat(trend.buckets.last().start).isEqualTo(LocalDateTime.of(2026, 12, 2, 18, 0))
            }
        }
    }

    @Nested
    @DisplayName("trendOfWorkOrder - 작업지시 하나의 공정값을 그 작업일의 칸마다 본다")
    inner class TrendOfWorkOrder {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그 작업일의 06시부터 다음 날 06시 전까지를 작업지시로 걸러 읽고 고른 공정값만 담는다`() {
                // given: 작업일은 12-01 이다
                every {
                    cycleLogMapper.findProcessTrend(LocalDateTime.of(2026, 12, 1, 6, 0), LocalDateTime.of(2026, 12, 2, 6, 0), 1, null, 9)
                } returns emptyList()

                // when
                val trend = cycleLogService.trendOfWorkOrder(9, LocalDate.of(2026, 12, 1), DefectBucket.HOUR, listOf(ProcessValue.MOLD_TEMP))

                // then
                assertThat(trend.buckets).hasSize(24)
                assertThat(trend.total.values.keys).containsExactly(ProcessValue.MOLD_TEMP)
            }
        }
    }

    @Nested
    @DisplayName("record - 사이클 하나를 적는다")
    inner class Record {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `처음 온 사이클이면 적고 RECORDED 를 돌려준다`() {
                // given
                every { cycleLogMapper.mergeCycleLog(CYCLE) } returns 1

                // when & then
                assertThat(cycleLogService.record(CYCLE)).isEqualTo(RecordOutcome.RECORDED)
                verify(exactly = 0) { cycleLogMapper.findCycleLog(any(), any()) }
            }

            @Test
            fun `같은 순번에 같은 내용이 있으면 소수의 자릿수가 달라도 DUPLICATE 를 돌려준다`() {
                // given: DB 는 250.40 을 250.4 로 돌려준다
                every { cycleLogMapper.mergeCycleLog(CYCLE) } returns 0
                every { cycleLogMapper.findCycleLog(3, 1201) } returns CYCLE.copy(cycleTimeSec = BigDecimal("42.3"), barrelTemp = BigDecimal("250.40"))

                // when & then
                assertThat(cycleLogService.record(CYCLE)).isEqualTo(RecordOutcome.DUPLICATE)
            }

            @Test
            fun `같은 순번에 시각, 작업지시, 사이클 타임, 공정값 중 하나라도 다르면 CONFLICT 를 돌려준다`() {
                // given
                every { cycleLogMapper.mergeCycleLog(CYCLE) } returns 0
                val others = listOf(
                    CYCLE.copy(occurredAt = CYCLE.occurredAt.plusDays(1)),
                    CYCLE.copy(workOrderId = 23),
                    CYCLE.copy(cycleTimeSec = BigDecimal("42.31")),
                    CYCLE.copy(cushion = null),
                )

                // when & then
                others.forEach {
                    every { cycleLogMapper.findCycleLog(3, 1201) } returns it
                    assertThat(cycleLogService.record(CYCLE)).isEqualTo(RecordOutcome.CONFLICT)
                }
            }
        }
    }

    companion object {
        private val CYCLE = CycleLog(
            3, 1201, 17, LocalDateTime.of(2026, 11, 24, 14, 5, 10), BigDecimal("42.30"),
            BigDecimal("250.4"), BigDecimal("60.2"), BigDecimal("80.1"), BigDecimal("140.3"), BigDecimal("55.0"), BigDecimal("4.41"), BigDecimal("8.0"),
        )
    }
}
