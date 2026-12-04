package com.minierp.core.master.mapper

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.transaction.annotation.Transactional

/** 설비를 읽는 SQL 을 실제 Oracle 에서 확인한다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class EquipmentMapperTest {

    @Autowired
    lateinit var equipmentMapper: EquipmentMapper

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Nested
    @DisplayName("findAll - 설비를 모두 읽는다")
    inner class FindAll {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `설비를 설비 코드의 순서로 돌려준다`() {
                // given: 넣는 순서와 코드의 순서가 다르다
                val eq07 = masterFixture.사출기("eq07")
                val as01 = masterFixture.조립기("as01")
                val eq01 = masterFixture.사출기("eq01")

                // when
                val equipments = equipmentMapper.findAll()

                // then
                assertThat(equipments.map { it.equipmentCode }).containsExactly("as01", "eq01", "eq07")
                assertThat(equipments.map { it.equipmentId }).containsExactly(as01, eq01, eq07)
            }

            @Test
            fun `설비가 없으면 빈 목록을 돌려준다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThat(equipmentMapper.findAll()).isEmpty()
            }
        }
    }
}
