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
import java.math.BigDecimal

/** 완제품에 들어가는 성형품을 읽는 SQL 을 실제 Oracle 에서 확인한다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class BomMapperTest {

    @Autowired
    lateinit var bomMapper: BomMapper

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Nested
    @DisplayName("findSemiComponents - 상위 품목에 들어가는 성형품을 읽는다")
    inner class FindSemiComponents {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `하위 품목 가운데 성형품만 돌려주고 원자재는 빼놓는다`() {
                // given: 완제품 1개 = 성형품 1개 + 클립 2개
                val finished = masterFixture.완제품("F-LH")
                val semi = masterFixture.반제품("S-LH")
                val clip = masterFixture.원자재("R-CLIP", "클립")
                masterFixture.자재명세(finished, semi, qtyPer = 1)
                masterFixture.자재명세(finished, clip, qtyPer = 2)

                // when
                val components = bomMapper.findSemiComponents(finished)

                // then
                assertThat(components).hasSize(1)
                assertThat(components.single().itemId).isEqualTo(semi)
                assertThat(components.single().qtyPer).isEqualByComparingTo(BigDecimal.ONE)
            }

            @Test
            fun `BOM 이 없으면 빈 목록을 돌려준다`() {
                // given: 품목만 있다
                val finished = masterFixture.완제품("F-LH")

                // when & then
                assertThat(bomMapper.findSemiComponents(finished)).isEmpty()
            }
        }
    }
}
