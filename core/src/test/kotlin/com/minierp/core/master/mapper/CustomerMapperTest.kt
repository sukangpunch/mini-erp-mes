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

/** 고객 매퍼의 SQL 을 실제 Oracle 에서 확인한다. 넣은 줄은 테스트가 끝날 때 되돌아간다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class CustomerMapperTest {

    @Autowired
    lateinit var customerMapper: CustomerMapper

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Nested
    @DisplayName("existsByCustomerId - 고객이 있는지 확인한다")
    inner class ExistsByCustomerId {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `있는 고객의 번호로 물으면 참이다`() {
                // given
                val customerId = masterFixture.고객("A사")

                // when & then
                assertThat(customerMapper.existsByCustomerId(customerId)).isTrue()
            }

            @Test
            fun `없는 고객의 번호로 물으면 거짓이다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertThat(customerMapper.existsByCustomerId(999_999_999)).isFalse()
            }
        }
    }

    @Nested
    @DisplayName("findAll - 고객을 번호 순으로 읽는다")
    inner class FindAll {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `등록한 순서인 번호 순으로 읽는다`() {
                // given
                val first = masterFixture.고객("B사")
                val second = masterFixture.고객("A사")

                // when
                val customers = customerMapper.findAll()

                // then
                assertThat(customers.map { it.customerId }).containsExactly(first, second)
                assertThat(customers.map { it.customerName }).containsExactly("B사", "A사")
            }
        }
    }
}
