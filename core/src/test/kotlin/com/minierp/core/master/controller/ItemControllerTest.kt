package com.minierp.core.master.controller

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.test.web.servlet.assertj.MockMvcTester
import org.springframework.transaction.annotation.Transactional

/**
 * 품목 목록 API를 실제 Oracle에서 확인한다. 수주를 넣는 화면이 고를 품목을 읽는다.
 * 테스트가 넣은 줄은 테스트가 끝날 때 되돌아간다(@Transactional).
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ItemControllerTest {

    @Autowired
    lateinit var mvc: MockMvcTester

    @Autowired
    lateinit var masterFixture: MasterFixture

    @BeforeEach
    fun `완제품 둘과 반제품, 원자재를 넣는다`() {
        masterFixture.완제품("F-RH", "사이드 몰딩 RH")
        masterFixture.완제품("F-LH", "사이드 몰딩 LH")
        masterFixture.반제품("S-LH")
        masterFixture.원자재("R-ASA")
    }

    @Nested
    @DisplayName("GET /api/master/items - 품목 목록을 읽는다")
    inner class GetAll {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `종류를 주지 않으면 모든 품목을 품목 코드 순으로 돌려준다`() {
                // given: 품목 넷은 @BeforeEach 에서 넣는다

                // when
                val result = mvc.get().uri("/api/master/items").exchange()

                // then
                assertThat(result).hasStatusOk()
                assertThat(result).bodyJson().extractingPath("$[*].itemCode").asArray()
                    .containsExactly("F-LH", "F-RH", "R-ASA", "S-LH")
                assertThat(result).bodyJson().extractingPath("$[0].itemName").isEqualTo("사이드 몰딩 LH")
                assertThat(result).bodyJson().extractingPath("$[0].itemType").isEqualTo("FINISHED")
            }

            @Test
            fun `완제품만 고르면 고객이 주문할 수 있는 품목만 돌려준다`() {
                // given: 품목 넷은 @BeforeEach 에서 넣는다

                // when
                val result = mvc.get().uri("/api/master/items?type=FINISHED").exchange()

                // then
                assertThat(result).hasStatusOk()
                assertThat(result).bodyJson().extractingPath("$[*].itemCode").asArray().containsExactly("F-LH", "F-RH")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 종류를 주면 400 과 INVALID_REQUEST 로 거절한다`() {
                // given: 품목 넷은 @BeforeEach 에서 넣는다

                // when
                val result = mvc.get().uri("/api/master/items?type=TOY").exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.BAD_REQUEST)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("INVALID_REQUEST")
                assertThat(result).bodyJson().extractingPath("$.details").asArray()
                    .containsExactly("type: 값의 모양이 올바르지 않습니다")
            }
        }
    }
}
