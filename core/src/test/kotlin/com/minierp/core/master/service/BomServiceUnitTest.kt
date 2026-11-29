package com.minierp.core.master.service

import com.minierp.core.master.dto.internal.SemiComponentDto
import com.minierp.core.master.mapper.BomMapper
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal

/** BOM 서비스의 로직을 매퍼 없이 확인한다. SQL 은 BomMapperTest 가 본다. */
class BomServiceUnitTest {

    private val bomMapper = mockk<BomMapper>()
    private val bomService = BomService(bomMapper)

    @Nested
    @DisplayName("findSemiComponents - 완제품에 들어가는 성형품을 읽는다")
    inner class FindSemiComponents {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 돌려준 성형품을 그대로 돌려준다`() {
                // given
                val components = listOf(SemiComponentDto(20, BigDecimal.ONE))
                every { bomMapper.findSemiComponents(10) } returns components

                // when & then
                assertThat(bomService.findSemiComponents(10)).isEqualTo(components)
            }
        }
    }
}
