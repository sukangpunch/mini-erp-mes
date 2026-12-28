package com.minierp.core.master.service

import com.minierp.core.master.mapper.DefectTypeMapper
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

/** 불량 유형 서비스의 로직을 매퍼 없이 확인한다. SQL 은 DefectTypeMapperTest 가 본다. */
class DefectTypeServiceUnitTest {

    private val defectTypeMapper = mockk<DefectTypeMapper>()
    private val defectTypeService = DefectTypeService(defectTypeMapper)

    @Nested
    @DisplayName("exists - 그 코드의 불량 유형이 있는지 본다")
    inner class Exists {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 본 것을 돌려준다`() {
                // given
                every { defectTypeMapper.existsByCode("SILVER_STREAK") } returns true
                every { defectTypeMapper.existsByCode("NONE") } returns false

                // when & then
                assertThat(defectTypeService.exists("SILVER_STREAK")).isTrue()
                assertThat(defectTypeService.exists("NONE")).isFalse()
            }
        }
    }
}
