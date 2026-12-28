package com.minierp.core.master.service

import com.minierp.core.master.dto.internal.MoldEquipmentOptionDto
import com.minierp.core.master.mapper.MoldMapper
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal

/** 금형 서비스의 로직을 매퍼 없이 확인한다. SQL 은 MoldMapperTest 가 본다. */
class MoldServiceUnitTest {

    private val moldMapper = mockk<MoldMapper>()
    private val moldService = MoldService(moldMapper)

    @Nested
    @DisplayName("countAvailable - 쓸 수 있는 금형을 센다")
    inner class CountAvailable {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 센 수를 돌려준다`() {
                // given
                every { moldMapper.countAvailableByItemId(10) } returns 2

                // when & then
                assertThat(moldService.countAvailable(10)).isEqualTo(2)
            }
        }
    }

    @Nested
    @DisplayName("findCavityCount - 금형의 칸 수를 읽는다")
    inner class FindCavityCount {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 읽은 칸 수를 돌려준다`() {
                // given
                every { moldMapper.findCavityCount(1) } returns 2

                // when & then
                assertThat(moldService.findCavityCount(1)).isEqualTo(2)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 금형이면 멈춘다`() {
                // given: 작업지시가 가리키는 금형은 외래 키로 반드시 있다. 없으면 데이터가 깨진 것이다
                every { moldMapper.findCavityCount(1) } returns null

                // when & then
                assertThatThrownBy { moldService.findCavityCount(1) }.isInstanceOf(IllegalStateException::class.java)
            }
        }
    }

    @Nested
    @DisplayName("findOptions - 금형과 설비의 조합을 읽는다")
    inner class FindOptions {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 돌려준 조합을 그대로 돌려준다`() {
                // given
                val options = listOf(MoldEquipmentOptionDto(1, "M-01", 3, "eq03", 2, BigDecimal("0.98"), BigDecimal("45")))
                every { moldMapper.findOptionsByItemId(10) } returns options

                // when & then
                assertThat(moldService.findOptions(10)).isEqualTo(options)
            }
        }
    }

    @Nested
    @DisplayName("findIdByCode - 금형 코드로 번호를 찾는다")
    inner class FindIdByCode {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `있으면 번호를 없으면 null 을 돌려준다`() {
                // given
                every { moldMapper.findIdByMoldCode("M-1") } returns 7
                every { moldMapper.findIdByMoldCode("M-9") } returns null

                // when & then
                assertThat(moldService.findIdByCode("M-1")).isEqualTo(7)
                assertThat(moldService.findIdByCode("M-9")).isNull()
            }
        }
    }
}
