package com.minierp.core.master.service

import com.minierp.core.master.domain.Shift
import com.minierp.core.master.mapper.ShiftMapper
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

/** 교대 서비스의 로직을 매퍼 없이 확인한다. SQL 은 ShiftMapperTest 가 본다. */
class ShiftServiceUnitTest {

    private val shiftMapper = mockk<ShiftMapper>()
    private val shiftService = ShiftService(shiftMapper)

    @Nested
    @DisplayName("findAll - 교대를 모두 읽는다")
    inner class FindAll {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 읽은 교대를 그대로 돌려준다`() {
                // given
                val shifts = listOf(Shift(1, "주간", "06:00", "18:00"), Shift(2, "야간", "18:00", "06:00"))
                every { shiftMapper.findAll() } returns shifts

                // when & then
                assertThat(shiftService.findAll()).isEqualTo(shifts)
            }
        }
    }
}
