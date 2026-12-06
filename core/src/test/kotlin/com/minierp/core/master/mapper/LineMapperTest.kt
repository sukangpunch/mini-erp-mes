package com.minierp.core.master.mapper

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.domain.LineType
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

/** 라인을 읽는 SQL 을 실제 Oracle 에서 확인한다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class LineMapperTest {

    @Autowired
    lateinit var lineMapper: LineMapper

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Nested
    @DisplayName("findAll - 라인을 모두 읽는다")
    inner class FindAll {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `라인을 넣은 순서(줄 번호의 순서)로 돌려준다`() {
                // given: 이름의 가나다 순서와 넣는 순서가 다르다
                val injection = masterFixture.라인("사출 1라인", "INJECTION")
                val assembly = masterFixture.라인("조립 1라인", "ASSEMBLY")
                val injection2 = masterFixture.라인("사출 2라인", "INJECTION")

                // when
                val lines = lineMapper.findAll()

                // then
                assertThat(lines).extracting("lineId", "lineName", "lineType").containsExactly(
                    tuple(injection, "사출 1라인", LineType.INJECTION),
                    tuple(assembly, "조립 1라인", LineType.ASSEMBLY),
                    tuple(injection2, "사출 2라인", LineType.INJECTION),
                )
            }

            @Test
            fun `라인이 없으면 빈 목록을 돌려준다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThat(lineMapper.findAll()).isEmpty()
            }
        }
    }
}
