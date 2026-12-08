package com.minierp.core.master.controller

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.test.web.servlet.assertj.MockMvcTester
import org.springframework.transaction.annotation.Transactional

/**
 * 고객 목록 API를 실제 Oracle에서 확인한다. 수주를 넣는 화면이 고를 고객을 읽는다.
 * 테스트가 넣은 줄은 테스트가 끝날 때 되돌아간다(@Transactional).
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CustomerControllerTest {

    @Autowired
    lateinit var mvc: MockMvcTester

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Nested
    @DisplayName("GET /api/master/customers - 고객 목록을 읽는다")
    inner class GetAll {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `고객을 등록한 순서로 번호와 이름을 돌려준다`() {
                // given
                val first = masterFixture.고객("B사")
                val second = masterFixture.고객("A사")

                // when
                val result = mvc.get().uri("/api/master/customers").exchange()

                // then
                assertThat(result).hasStatusOk()
                assertThat(result).bodyJson().extractingPath("$[*].customerId").asArray()
                    .containsExactly(first.toInt(), second.toInt())
                assertThat(result).bodyJson().extractingPath("$[*].customerName").asArray().containsExactly("B사", "A사")
            }
        }
    }
}
