package com.minierp.core.master.service

import com.minierp.core.master.mapper.CustomerMapper
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

/** 고객 서비스의 로직을 매퍼 없이 확인한다. 스프링도 DB도 띄우지 않는다. */
class CustomerServiceUnitTest {

    private val customerMapper = mockk<CustomerMapper>()
    private val customerService = CustomerService(customerMapper)

    @Nested
    @DisplayName("exists - 고객이 있는지 확인한다")
    inner class Exists {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 있다고 하면 있다고 답한다`() {
                // given
                every { customerMapper.existsByCustomerId(7) } returns true

                // when
                val exists = customerService.exists(7)

                // then
                assertThat(exists).isTrue()
                verify(exactly = 1) { customerMapper.existsByCustomerId(7) }
            }

            @Test
            fun `매퍼가 없다고 하면 없다고 답한다`() {
                // given
                every { customerMapper.existsByCustomerId(999) } returns false

                // when & then
                assertThat(customerService.exists(999)).isFalse()
            }
        }
    }
}
