package com.minierp.core.mes.quality.service

import com.minierp.core.mes.quality.dto.internal.ShiftDefectQtyDto
import com.minierp.core.mes.quality.mapper.DefectRecordMapper
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** 불량 기록 서비스의 로직을 매퍼 없이 확인한다. SQL 은 DefectRecordMapperTest 가 본다. */
class DefectRecordServiceUnitTest {

    private val defectRecordMapper = mockk<DefectRecordMapper>()
    private val defectRecordService = DefectRecordService(defectRecordMapper)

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
}
