package com.minierp.core.master.service

import com.minierp.core.master.domain.Equipment
import com.minierp.core.master.mapper.EquipmentMapper
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

/** 설비 서비스의 로직을 매퍼 없이 확인한다. SQL 은 EquipmentMapperTest 가 본다. */
class EquipmentServiceUnitTest {

    private val equipmentMapper = mockk<EquipmentMapper>()
    private val equipmentService = EquipmentService(equipmentMapper)

    @Nested
    @DisplayName("findAll - 설비를 모두 읽는다")
    inner class FindAll {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 읽은 설비를 그대로 돌려준다`() {
                // given
                val equipments = listOf(Equipment(1, 10, "eq01", "사출기 1", 850), Equipment(2, 20, "as01", "조립기 1", null))
                every { equipmentMapper.findAll() } returns equipments

                // when & then
                assertThat(equipmentService.findAll()).isEqualTo(equipments)
            }
        }
    }

    @Nested
    @DisplayName("findIdByCode - 설비 코드로 줄 번호를 읽는다")
    inner class FindIdByCode {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 읽은 번호를 그대로 돌려주고 없으면 null 을 돌려준다`() {
                // given
                every { equipmentMapper.findIdByEquipmentCode("eq03") } returns 3
                every { equipmentMapper.findIdByEquipmentCode("eq99") } returns null

                // when & then
                assertThat(equipmentService.findIdByCode("eq03")).isEqualTo(3)
                assertThat(equipmentService.findIdByCode("eq99")).isNull()
            }
        }
    }
}
