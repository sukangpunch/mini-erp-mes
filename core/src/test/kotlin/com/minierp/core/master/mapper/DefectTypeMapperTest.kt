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

/** 불량 유형을 코드로 찾는 SQL 을 실제 Oracle 에서 확인한다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class DefectTypeMapperTest {

    @Autowired
    lateinit var defectTypeMapper: DefectTypeMapper

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Nested
    @DisplayName("existsByCode - 그 코드의 불량 유형이 있는지 본다")
    inner class ExistsByCode {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `있는 코드는 참이고 없는 코드는 거짓이다`() {
                // given
                masterFixture.불량_유형("TEST_DEFECT")

                // when & then
                assertThat(defectTypeMapper.existsByCode("TEST_DEFECT")).isTrue()
                assertThat(defectTypeMapper.existsByCode("NO_SUCH_DEFECT")).isFalse()
            }
        }
    }
}
