package com.minierp.core.master.mapper

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.tuple
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.transaction.annotation.Transactional

/** 교대를 읽는 SQL 을 실제 Oracle 에서 확인한다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class ShiftMapperTest {

    @Autowired
    lateinit var shiftMapper: ShiftMapper

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Nested
    @DisplayName("findAll - 교대를 모두 읽는다")
    inner class FindAll {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `교대를 시작하는 시각의 순서로 돌려준다`() {
                // given: 주간과 야간
                masterFixture.교대()

                // when & then
                assertThat(shiftMapper.findAll()).extracting("shiftName", "startTime", "endTime")
                    .containsExactly(tuple("주간", "06:00", "18:00"), tuple("야간", "18:00", "06:00"))
            }

            @Test
            fun `교대가 없으면 빈 목록을 돌려준다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThat(shiftMapper.findAll()).isEmpty()
            }
        }
    }
}
