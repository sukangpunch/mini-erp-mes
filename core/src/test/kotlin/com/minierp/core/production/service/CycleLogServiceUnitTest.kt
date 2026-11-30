package com.minierp.core.production.service

import com.minierp.core.production.dto.internal.ShiftCycleCountDto
import com.minierp.core.production.mapper.CycleLogMapper
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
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
}
