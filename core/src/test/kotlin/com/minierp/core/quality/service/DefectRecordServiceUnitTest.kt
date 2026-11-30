package com.minierp.core.quality.service

import com.minierp.core.quality.dto.internal.ShiftDefectQtyDto
import com.minierp.core.quality.mapper.DefectRecordMapper
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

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
            fun `매퍼가 더한 것을 그대로 돌려준다`() {
                // given
                val defects = listOf(ShiftDefectQtyDto(1, 2))
                every { defectRecordMapper.findDefectQtyByShift(7) } returns defects

                // when & then
                assertThat(defectRecordService.findDefectQtyByShift(7)).isEqualTo(defects)
            }
        }
    }
}
