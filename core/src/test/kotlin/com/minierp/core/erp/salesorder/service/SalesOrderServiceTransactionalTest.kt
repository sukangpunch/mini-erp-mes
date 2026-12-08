package com.minierp.core.erp.salesorder.service

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.mapper.SalesOrderMapper
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 수주의 머리와 줄이 한 트랜잭션으로 묶여 있는지 실제 Oracle 에서 확인한다.
 * 테스트를 롤백으로 감싸면 서비스의 트랜잭션이 테스트의 것에 묻혀 확인할 수 없다.
 * 그래서 실제로 커밋하게 두고, 끝난 뒤에 넣은 것을 지운다.
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
class SalesOrderServiceTransactionalTest {

    @Autowired
    lateinit var salesOrderService: SalesOrderService

    @Autowired
    lateinit var salesOrderMapper: SalesOrderMapper

    @Autowired
    lateinit var masterFixture: MasterFixture

    @AfterEach
    fun `넣은 것을 지운다`() {
        masterFixture.수주와_기준정보를_지운다()
    }

    @Nested
    @DisplayName("register - 수주를 저장한다")
    inner class Register {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `머리와 줄을 모두 넣으면 함께 커밋된다`() {
                // given
                val customerId = masterFixture.고객("A사")
                val itemId = masterFixture.완제품("F-LH")

                // when
                val registered = salesOrderService.register(order(customerId, line(itemId, "F-LH")))

                // then: 서비스가 돌아온 뒤 다른 트랜잭션에서 읽어도 보인다
                assertThat(salesOrderMapper.countSalesOrders()).isEqualTo(1)
                assertThat(salesOrderMapper.findLinesByOrderNo(registered.orderNo)).hasSize(1)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `줄을 넣다 실패하면 먼저 넣은 머리도 남지 않는다`() {
                // given: 둘째 줄의 품목이 없어, 머리를 넣은 뒤 줄을 넣는 문장이 외래 키에 걸린다
                val customerId = masterFixture.고객("A사")
                val itemId = masterFixture.완제품("F-LH")

                // when & then
                assertThatThrownBy {
                    salesOrderService.register(order(customerId, line(itemId, "F-LH"), line(999_999_999, "NOPE")))
                }.isInstanceOf(DataIntegrityViolationException::class.java)
                assertThat(salesOrderMapper.countSalesOrders()).isZero()
            }
        }
    }

    private fun order(
        customerId: Long,
        vararg lines: NewSalesOrderLineDto,
    ) = NewSalesOrderDto(customerId, "PO-100", LocalDateTime.of(2026, 11, 23, 9, 0), lines.toList())

    private fun line(
        itemId: Long,
        itemCode: String,
    ) = NewSalesOrderLineDto(itemId, itemCode, 2000, LocalDate.of(2026, 11, 27))
}
