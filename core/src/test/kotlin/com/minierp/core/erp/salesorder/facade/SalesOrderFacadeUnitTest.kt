package com.minierp.core.erp.salesorder.facade

import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.gameclock.exception.GameClockErrorCode.CONFIRMATION_WAITING
import com.minierp.core.gameclock.service.ScheduledJobRunService
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.exception.CommonErrorCode.INVALID_REQUEST
import com.minierp.core.master.domain.Item
import com.minierp.core.master.domain.ItemType
import com.minierp.core.master.domain.ItemUnit
import com.minierp.core.master.service.CustomerService
import com.minierp.core.master.service.ItemService
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.dto.internal.RegisteredSalesOrderDto
import com.minierp.core.erp.salesorder.dto.request.RegisterSalesOrderLineRequest
import com.minierp.core.erp.salesorder.dto.request.RegisterSalesOrderRequest
import com.minierp.core.erp.salesorder.exception.SalesOrderErrorCode.CUSTOMER_NOT_FOUND
import com.minierp.core.erp.salesorder.exception.SalesOrderErrorCode.INVALID_LINES
import com.minierp.core.erp.salesorder.service.SalesOrderService
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 수주 등록의 업무 규칙을 서비스 없이 확인한다. 스프링도 DB도 띄우지 않는다.
 * 같은 갈래를 SalesOrderControllerTest 가 실제 Oracle 에서 끝까지 본다. 규칙이 바뀌면 두 곳을 함께 고친다.
 */
class SalesOrderFacadeUnitTest {

    private val salesOrderService = mockk<SalesOrderService>()
    private val customerService = mockk<CustomerService>()
    private val itemService = mockk<ItemService>()
    private val scheduledJobRunService = mockk<ScheduledJobRunService>()

    // 통합 테스트와 같은 멈춘 시계를 쓴다. 지금은 2026-11-23 월요일 오전 9시다
    private val clock = FixedClockConfiguration().fixedClock()
    private val salesOrderFacade = SalesOrderFacade(salesOrderService, customerService, itemService, scheduledJobRunService, clock)

    private val saved = slot<NewSalesOrderDto>()

    @BeforeEach
    fun `고객 1이 있고 품목 넷이 있으며 저장은 성공한다`() {
        every { scheduledJobRunService.checkNotWaiting() } returns Unit
        every { customerService.exists(1) } returns true
        every { itemService.findByItemCodes(any()) } answers {
            firstArg<Collection<String>>().mapNotNull { code -> ITEMS[code]?.let { code to it } }.toMap()
        }
        every { salesOrderService.register(capture(saved)) } returns RegisteredSalesOrderDto("SO-20261123-000001", created = true)
    }

    @Nested
    @DisplayName("register - 기준정보를 확인하고 수주를 저장하러 넘긴다")
    inner class Register {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `받을 수 있는 주문이면 품목 코드를 품목 번호로 바꿔 서비스에 넘기고 그 결과를 돌려준다`() {
                // given
                val request = request(
                    customerPoNo = "PO-100",
                    lines = listOf(line("F-LH", 2000, "2026-11-27"), line("F-RH", 1500, "2026-11-30")),
                )

                // when
                val registered = salesOrderFacade.register(request)

                // then
                assertThat(registered).isEqualTo(RegisteredSalesOrderDto("SO-20261123-000001", created = true))
                assertThat(saved.captured).isEqualTo(
                    NewSalesOrderDto(
                        customerId = 1,
                        customerPoNo = "PO-100",
                        orderedAt = NOW,
                        lines = listOf(
                            NewSalesOrderLineDto(10, "F-LH", 2000, LocalDate.of(2026, 11, 27)),
                            NewSalesOrderLineDto(11, "F-RH", 1500, LocalDate.of(2026, 11, 30)),
                        ),
                    ),
                )
            }

            @Test
            fun `주문한 시각을 보내지 않으면 시계의 지금으로 채운다`() {
                // given: 시계는 2026-11-23 09:00 에 멈춰 있다

                // when
                salesOrderFacade.register(request(orderedAt = null))

                // then
                assertThat(saved.captured.orderedAt).isEqualTo(NOW)
            }

            @Test
            fun `주문한 시각을 보내면 과거라도 그 시각을 쓰고 납기도 그 날짜와 견준다`() {
                // given: 시뮬레이터가 가상 시계로 3월의 주문을 넣는다. 납기는 오늘보다 앞이지만 주문한 날보다는 뒤다
                val march = LocalDateTime.of(2026, 3, 9, 8, 30)

                // when
                salesOrderFacade.register(request(orderedAt = march, lines = listOf(line("F-LH", 2000, "2026-03-13"))))

                // then
                assertThat(saved.captured.orderedAt).isEqualTo(march)
            }

            @Test
            fun `납기가 주문한 날과 같으면 받는다`() {
                // given: 앞이면 받지 않지만 같은 날은 받는다

                // when
                salesOrderFacade.register(request(lines = listOf(line("F-LH", 2000, "2026-11-23"))))

                // then
                assertThat(saved.captured.lines).hasSize(1)
            }

            @Test
            fun `발주번호의 앞뒤 빈칸은 떼고 빈 글자뿐이면 없는 것으로 넘긴다`() {
                // given: 따로 준비할 것이 없다

                // when
                salesOrderFacade.register(request(customerPoNo = "  PO-100  "))
                val trimmed = saved.captured.customerPoNo
                salesOrderFacade.register(request(customerPoNo = "   "))
                val blank = saved.captured.customerPoNo

                // then
                assertThat(trimmed).isEqualTo("PO-100")
                assertThat(blank).isNull()
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `계획이나 출하의 확인을 기다리는 중이면 아무것도 확인하지 않고 거절한다 (CNF-03-1)`() {
                // given
                every { scheduledJobRunService.checkNotWaiting() } throws BusinessException(CONFIRMATION_WAITING)

                // when & then
                assertThatThrownBy { salesOrderFacade.register(request()) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode").isEqualTo(CONFIRMATION_WAITING)
                verify(exactly = 0) { customerService.exists(any()) }
                verify(exactly = 0) { salesOrderService.register(any()) }
            }

            @Test
            fun `빈 줄이 있으면 몇째 줄인지 모두 알리고 고객도 확인하지 않는다`() {
                // given: "lines": [정상, null, null]
                val request = request(lines = listOf(line("F-LH", 2000, "2026-11-27"), null, null))

                // when & then
                assertThatThrownBy { salesOrderFacade.register(request) }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(INVALID_REQUEST)
                        assertThat(it.details).containsExactly("lines[1]: 빈 줄이 있습니다", "lines[2]: 빈 줄이 있습니다")
                    }
                verify(exactly = 0) { customerService.exists(any()) }
                verify(exactly = 0) { salesOrderService.register(any()) }
            }

            @Test
            fun `없는 고객이면 받지 않고 품목도 찾지 않는다`() {
                // given
                every { customerService.exists(999) } returns false

                // when & then
                assertThatThrownBy { salesOrderFacade.register(request(customerId = 999)) }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(CUSTOMER_NOT_FOUND)
                        assertThat(it.details).containsExactly("customerId: 999")
                    }
                verify(exactly = 0) { itemService.findByItemCodes(any()) }
                verify(exactly = 0) { salesOrderService.register(any()) }
            }

            @Test
            fun `없는 품목을 주문하면 받지 않는다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertRejectedLines(listOf(line("NOPE", 100, "2026-11-27")), "1번 줄: 없는 품목입니다 (NOPE)")
            }

            @Test
            fun `원자재를 주문하면 받지 않는다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertRejectedLines(listOf(line("R-RESIN", 500, "2026-11-27")), "1번 줄: 원자재는 주문할 수 없습니다 (R-RESIN)")
            }

            @Test
            fun `반제품을 주문하면 받지 않는다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertRejectedLines(listOf(line("S-LH", 100, "2026-11-27")), "1번 줄: 반제품은 주문할 수 없습니다 (S-LH)")
            }

            @Test
            fun `납기가 주문한 날보다 앞이면 받지 않는다`() {
                // given: 주문한 날은 시계의 오늘, 2026-11-23 이다

                // when & then
                assertRejectedLines(
                    listOf(line("F-LH", 100, "2026-11-22")),
                    "1번 줄: 납기가 주문한 날보다 앞입니다 (2026-11-22)",
                )
            }

            @Test
            fun `줄 하나라도 받을 수 없으면 정상인 줄이 있어도 전체를 받지 않고 틀린 줄을 모두 알린다`() {
                // given: 1번은 정상, 2번은 원자재, 3번은 반제품, 4번은 없는 품목, 5번은 납기가 앞
                val lines = listOf(
                    line("F-LH", 2000, "2026-11-27"),
                    line("R-RESIN", 500, "2026-11-27"),
                    line("S-LH", 100, "2026-11-27"),
                    line("NOPE", 100, "2026-11-27"),
                    line("F-RH", 100, "2026-11-22"),
                )

                // when & then
                assertRejectedLines(
                    lines,
                    "2번 줄: 원자재는 주문할 수 없습니다 (R-RESIN)",
                    "3번 줄: 반제품은 주문할 수 없습니다 (S-LH)",
                    "4번 줄: 없는 품목입니다 (NOPE)",
                    "5번 줄: 납기가 주문한 날보다 앞입니다 (2026-11-22)",
                )
            }

            @Test
            fun `완제품이 아닌 품목은 납기가 틀려도 종류의 문제만 알린다`() {
                // given: 원자재이면서 납기도 앞이다. 줄마다 이유는 하나만 알린다

                // when & then
                assertRejectedLines(listOf(line("R-RESIN", 500, "2026-11-22")), "1번 줄: 원자재는 주문할 수 없습니다 (R-RESIN)")
            }

            private fun assertRejectedLines(
                lines: List<RegisterSalesOrderLineRequest>,
                vararg problems: String,
            ) {
                assertThatThrownBy { salesOrderFacade.register(request(lines = lines)) }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(INVALID_LINES)
                        assertThat(it.details).containsExactly(*problems)
                    }
                verify(exactly = 0) { salesOrderService.register(any()) }
            }
        }
    }

    private fun request(
        customerId: Long = 1,
        customerPoNo: String? = null,
        orderedAt: LocalDateTime? = null,
        lines: List<RegisterSalesOrderLineRequest?> = listOf(line("F-LH", 2000, "2026-11-27")),
    ) = RegisterSalesOrderRequest(customerId, customerPoNo, orderedAt, lines)

    private fun line(
        itemCode: String,
        orderQty: Long,
        dueDate: String,
    ) = RegisterSalesOrderLineRequest(itemCode, orderQty, LocalDate.parse(dueDate))

    companion object {
        private val NOW: LocalDateTime = FixedClockConfiguration.NOW
        private val ITEMS = mapOf(
            "F-LH" to Item(10, "F-LH", "사이드 몰딩 LH", ItemType.FINISHED, ItemUnit.EA),
            "F-RH" to Item(11, "F-RH", "사이드 몰딩 RH", ItemType.FINISHED, ItemUnit.EA),
            "S-LH" to Item(20, "S-LH", "사이드 몰딩 LH 성형품", ItemType.SEMI, ItemUnit.EA),
            "R-RESIN" to Item(30, "R-RESIN", "수지", ItemType.RAW, ItemUnit.KG),
        )
    }
}
