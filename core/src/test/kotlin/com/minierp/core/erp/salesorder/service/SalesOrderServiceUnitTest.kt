package com.minierp.core.erp.salesorder.service

import com.minierp.core.global.config.ClockConfig
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.exception.CommonErrorCode.INVALID_REQUEST
import com.minierp.core.erp.salesorder.domain.OrderLineStatus
import com.minierp.core.erp.salesorder.domain.SalesOrder
import com.minierp.core.erp.salesorder.domain.SalesOrderLine
import com.minierp.core.erp.salesorder.dto.internal.DeliveryRiskLineDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.dto.internal.OpenSalesOrderLineDto
import com.minierp.core.erp.salesorder.dto.internal.PlannedSalesOrderLineDto
import com.minierp.core.erp.salesorder.dto.internal.RegisteredSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.SalesOrderHeadDto
import com.minierp.core.erp.salesorder.dto.internal.SalesOrderLineDto
import com.minierp.core.erp.salesorder.dto.internal.SalesOrderSummaryDto
import com.minierp.core.erp.salesorder.exception.SalesOrderErrorCode.DUPLICATE_CUSTOMER_PO_NO
import com.minierp.core.erp.salesorder.exception.SalesOrderErrorCode.LINE_NOT_FOUND
import com.minierp.core.erp.salesorder.exception.SalesOrderErrorCode.LINE_NOT_OPEN
import com.minierp.core.erp.salesorder.exception.SalesOrderErrorCode.LINE_NOT_PLANNED
import com.minierp.core.erp.salesorder.exception.SalesOrderErrorCode.SALES_ORDER_NOT_FOUND
import com.minierp.core.erp.salesorder.mapper.SalesOrderMapper
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.dao.DuplicateKeyException
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 수주 서비스의 로직을 매퍼 없이 확인한다. 스프링도 DB도 띄우지 않는다.
 * SQL 이 맞는지는 SalesOrderMapperTest 가, 머리와 줄이 함께 되돌아가는지는 SalesOrderServiceTransactionalTest 가,
 * 동시에 온 주문은 SalesOrderServiceConcurrencyTest 가 본다.
 */
class SalesOrderServiceUnitTest {

    private val salesOrderMapper = mockk<SalesOrderMapper>()
    private val clock = Clock.fixed(ORDERED_AT.atZone(ClockConfig.ZONE).toInstant(), ClockConfig.ZONE)
    private val salesOrderService = SalesOrderService(salesOrderMapper, clock)

    @Nested
    @DisplayName("register - 수주를 저장한다")
    inner class Register {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `새 주문이면 주문한 날짜와 순번으로 수주번호를 매기고 머리와 줄을 넣는다`() {
                // given: 같은 발주번호의 수주가 아직 없고, 시퀀스는 머리에 42, 줄에 7과 8을 준다
                every { salesOrderMapper.findOrderNoByCustomerPoNo(1, "PO-100") } returns null
                every { salesOrderMapper.findNextSalesOrderId() } returns 42
                every { salesOrderMapper.findNextSalesOrderLineIds(2) } returns listOf(7, 8)
                val savedHead = slot<SalesOrder>()
                val savedLines = slot<List<SalesOrderLine>>()
                every { salesOrderMapper.insertSalesOrder(capture(savedHead)) } just runs
                every { salesOrderMapper.insertSalesOrderLines(capture(savedLines)) } just runs

                // when
                val registered = salesOrderService.register(
                    order(customerPoNo = "PO-100", lines = listOf(line(10, "F-LH", 2000), line(11, "F-RH", 1500))),
                )

                // then: 순번은 여섯 자리로 채운다
                assertThat(registered).isEqualTo(RegisteredSalesOrderDto("SO-20261123-000042", created = true))
                assertThat(savedHead.captured).isEqualTo(SalesOrder(42, "SO-20261123-000042", 1, "PO-100", ORDERED_AT))

                // then: 줄 번호는 1부터 보낸 순서대로, 상태는 OPEN 이다
                assertThat(savedLines.captured).containsExactly(
                    SalesOrderLine(7, 42, 1, 10, 2000, DUE_DATE, OrderLineStatus.OPEN),
                    SalesOrderLine(8, 42, 2, 11, 1500, DUE_DATE, OrderLineStatus.OPEN),
                )
            }

            @Test
            fun `발주번호가 없으면 이미 있는 수주를 찾지 않고 새로 넣는다`() {
                // given: 발주번호가 없으면 다시 온 것인지 알아볼 방법이 없다
                stubNewOrder(salesOrderId = 42, lineIds = listOf(7))

                // when
                val registered = salesOrderService.register(order(customerPoNo = null))

                // then
                assertThat(registered.created).isTrue()
                verify(exactly = 0) { salesOrderMapper.findOrderNoByCustomerPoNo(any(), any()) }
            }

            @Test
            fun `같은 발주번호의 수주가 같은 내용으로 이미 있으면 넣지 않고 그 수주번호를 돌려준다`() {
                // given
                every { salesOrderMapper.findOrderNoByCustomerPoNo(1, "PO-100") } returns "SO-20261123-000001"
                every { salesOrderMapper.findLinesByOrderNo("SO-20261123-000001") } returns listOf(savedLine(1, "F-LH", 2000))

                // when
                val registered = salesOrderService.register(order(customerPoNo = "PO-100", lines = listOf(line(10, "F-LH", 2000))))

                // then
                assertThat(registered).isEqualTo(RegisteredSalesOrderDto("SO-20261123-000001", created = false))
                verify(exactly = 0) { salesOrderMapper.insertSalesOrder(any()) }
                verify(exactly = 0) { salesOrderMapper.insertSalesOrderLines(any()) }
            }

            @Test
            fun `이미 있는 수주와 줄의 순서만 다르면 같은 주문으로 본다`() {
                // given: 저장된 것은 LH, RH 의 순서다
                every { salesOrderMapper.findOrderNoByCustomerPoNo(1, "PO-100") } returns "SO-20261123-000001"
                every { salesOrderMapper.findLinesByOrderNo("SO-20261123-000001") } returns
                    listOf(savedLine(1, "F-LH", 2000), savedLine(2, "F-RH", 1500))

                // when: RH, LH 의 순서로 다시 왔다
                val registered = salesOrderService.register(
                    order(customerPoNo = "PO-100", lines = listOf(line(11, "F-RH", 1500), line(10, "F-LH", 2000))),
                )

                // then
                assertThat(registered.created).isFalse()
            }

            @Test
            fun `넣는 순간 같은 발주번호가 먼저 들어가 유일 인덱스에 걸리면 먼저 들어간 수주를 다시 읽어 돌려준다`() {
                // given: 처음 확인할 때는 없었고, 넣다가 걸린 뒤 다시 읽으니 있다
                every { salesOrderMapper.findOrderNoByCustomerPoNo(1, "PO-100") } returnsMany listOf(null, "SO-20261123-000001")
                every { salesOrderMapper.findNextSalesOrderId() } returns 42
                every { salesOrderMapper.insertSalesOrder(any()) } throws
                    DuplicateKeyException("ORA-00001: unique constraint (APP.UK_SALES_ORDER_CUSTOMER_PO_NO) violated")
                every { salesOrderMapper.findLinesByOrderNo("SO-20261123-000001") } returns listOf(savedLine(1, "F-LH", 2000))

                // when
                val registered = salesOrderService.register(order(customerPoNo = "PO-100", lines = listOf(line(10, "F-LH", 2000))))

                // then: 오류가 아니라 이미 있는 수주로 답한다. 줄은 넣지 않는다
                assertThat(registered).isEqualTo(RegisteredSalesOrderDto("SO-20261123-000001", created = false))
                verify(exactly = 0) { salesOrderMapper.insertSalesOrderLines(any()) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `줄이 하나도 없으면 넣지 않는다`() {
                // given: 요청의 검증이 막지만, 배치처럼 다른 곳에서 부를 때도 막는다

                // when & then
                assertThatThrownBy { salesOrderService.register(order(lines = emptyList())) }
                    .isInstanceOf(IllegalArgumentException::class.java)
                verify(exactly = 0) { salesOrderMapper.insertSalesOrder(any()) }
            }

            @Test
            fun `같은 발주번호의 수주가 다른 내용으로 이미 있으면 거절하고 이미 있는 수주번호를 알린다`() {
                // given: 저장된 것은 2000개다
                every { salesOrderMapper.findOrderNoByCustomerPoNo(1, "PO-100") } returns "SO-20261123-000001"
                every { salesOrderMapper.findLinesByOrderNo("SO-20261123-000001") } returns listOf(savedLine(1, "F-LH", 2000))

                // when & then: 3000개로 다시 왔다
                assertThatThrownBy {
                    salesOrderService.register(order(customerPoNo = "PO-100", lines = listOf(line(10, "F-LH", 3000))))
                }.isInstanceOfSatisfying(BusinessException::class.java) {
                    assertThat(it.errorCode).isEqualTo(DUPLICATE_CUSTOMER_PO_NO)
                    assertThat(it.details).containsExactly("이미 있는 수주: SO-20261123-000001")
                }
                verify(exactly = 0) { salesOrderMapper.insertSalesOrder(any()) }
            }

            @Test
            fun `줄의 수가 다르면 다른 내용으로 본다`() {
                // given: 저장된 것은 줄이 둘이다
                every { salesOrderMapper.findOrderNoByCustomerPoNo(1, "PO-100") } returns "SO-20261123-000001"
                every { salesOrderMapper.findLinesByOrderNo("SO-20261123-000001") } returns
                    listOf(savedLine(1, "F-LH", 2000), savedLine(2, "F-RH", 1500))

                // when & then: 줄 하나만 다시 왔다
                assertThatThrownBy {
                    salesOrderService.register(order(customerPoNo = "PO-100", lines = listOf(line(10, "F-LH", 2000))))
                }.isInstanceOfSatisfying(BusinessException::class.java) {
                    assertThat(it.errorCode).isEqualTo(DUPLICATE_CUSTOMER_PO_NO)
                }
            }

            @Test
            fun `다른 유일 제약에 걸린 것이면 다시 읽지 않고 그 오류를 그대로 던진다`() {
                // given: 수주번호가 겹친 경우처럼, 발주번호의 인덱스가 아닌 것에 걸렸다
                every { salesOrderMapper.findOrderNoByCustomerPoNo(1, "PO-100") } returns null
                every { salesOrderMapper.findNextSalesOrderId() } returns 42
                val otherConstraint = DuplicateKeyException("ORA-00001: unique constraint (APP.UK_SALES_ORDER_ORDER_NO) violated")
                every { salesOrderMapper.insertSalesOrder(any()) } throws otherConstraint

                // when & then
                assertThatThrownBy { salesOrderService.register(order(customerPoNo = "PO-100")) }.isSameAs(otherConstraint)
                verify(exactly = 1) { salesOrderMapper.findOrderNoByCustomerPoNo(1, "PO-100") }
            }

            @Test
            fun `발주번호 없는 주문이 유일 제약에 걸리면 다시 읽지 않고 그 오류를 그대로 던진다`() {
                // given: 발주번호가 없는 주문은 발주번호의 인덱스에 걸릴 수 없다. 걸린다면 수주번호 같은 다른 제약이고,
                // 다시 읽을 기준(발주번호)도 없다
                every { salesOrderMapper.findNextSalesOrderId() } returns 42
                val duplicate = DuplicateKeyException("ORA-00001: unique constraint (APP.UK_SALES_ORDER_ORDER_NO) violated")
                every { salesOrderMapper.insertSalesOrder(any()) } throws duplicate

                // when & then
                assertThatThrownBy { salesOrderService.register(order(customerPoNo = null)) }.isSameAs(duplicate)
                verify(exactly = 0) { salesOrderMapper.findOrderNoByCustomerPoNo(any(), any()) }
            }
        }
    }

    @Nested
    @DisplayName("get - 수주 한 건을 읽는다")
    inner class Get {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `수주번호로 찾으면 머리와 줄을 하나의 응답으로 묶는다`() {
                // given
                every { salesOrderMapper.findHeadByOrderNo("SO-1") } returns SalesOrderHeadDto("SO-1", 1, "A사", "PO-100", ORDERED_AT)
                every { salesOrderMapper.findLinesByOrderNo("SO-1") } returns listOf(savedLine(1, "F-LH", 2000))

                // when
                val found = salesOrderService.get("SO-1")

                // then
                assertThat(found.orderNo).isEqualTo("SO-1")
                assertThat(found.customerName).isEqualTo("A사")
                assertThat(found.lines).singleElement().satisfies({
                    assertThat(it.itemCode).isEqualTo("F-LH")
                    assertThat(it.orderQty).isEqualTo(2000)
                })
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 수주번호로 찾으면 찾을 수 없다고 알리고 줄은 읽지 않는다`() {
                // given
                every { salesOrderMapper.findHeadByOrderNo("SO-NOPE") } returns null

                // when & then
                assertThatThrownBy { salesOrderService.get("SO-NOPE") }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(SALES_ORDER_NOT_FOUND)
                        assertThat(it.details).containsExactly("SO-NOPE")
                    }
                verify(exactly = 0) { salesOrderMapper.findLinesByOrderNo(any()) }
            }
        }
    }

    @Nested
    @DisplayName("getDetail - 다른 모듈이 쓰도록 수주 한 건을 내부의 모양으로 읽는다")
    inner class GetDetail {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `수주번호로 찾으면 머리와 줄을 그대로 묶어 돌려준다`() {
                // given
                val head = SalesOrderHeadDto("SO-1", 1, "A사", "PO-100", ORDERED_AT)
                val lines = listOf(savedLine(1, "F-LH", 2000), savedLine(2, "F-RH", 1500))
                every { salesOrderMapper.findHeadByOrderNo("SO-1") } returns head
                every { salesOrderMapper.findLinesByOrderNo("SO-1") } returns lines

                // when
                val found = salesOrderService.getDetail("SO-1")

                // then
                assertThat(found.head).isEqualTo(head)
                assertThat(found.lines).isEqualTo(lines)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 수주번호로 찾으면 찾을 수 없다고 알리고 줄은 읽지 않는다`() {
                // given
                every { salesOrderMapper.findHeadByOrderNo("SO-NOPE") } returns null

                // when & then
                assertThatThrownBy { salesOrderService.getDetail("SO-NOPE") }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(SALES_ORDER_NOT_FOUND)
                        assertThat(it.details).containsExactly("SO-NOPE")
                    }
                verify(exactly = 0) { salesOrderMapper.findLinesByOrderNo(any()) }
            }
        }
    }

    @Nested
    @DisplayName("getPage - 수주의 목록을 쪽으로 읽는다")
    inner class GetPage {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `쪽 번호와 크기를 건너뛸 줄 수로 바꿔 읽고 전체 수와 함께 돌려준다`() {
                // given: 2쪽(0부터 셈), 크기 20 이면 앞의 40줄을 건너뛴다
                every { salesOrderMapper.findSummaries(40, 20) } returns
                    listOf(SalesOrderSummaryDto("SO-1", 1, "A사", null, ORDERED_AT, 3))
                every { salesOrderMapper.countSalesOrders() } returns 41

                // when
                val page = salesOrderService.getPage(page = 2, size = 20)

                // then
                assertThat(page.page).isEqualTo(2)
                assertThat(page.size).isEqualTo(20)
                assertThat(page.total).isEqualTo(41)
                assertThat(page.items).singleElement().satisfies({
                    assertThat(it.orderNo).isEqualTo("SO-1")
                    assertThat(it.lineCount).isEqualTo(3)
                })
            }

            @Test
            fun `쪽 번호가 커도 건너뛸 줄 수가 넘치지 않는다`() {
                // given: Int 끼리 곱하면 넘치는 크기다. Long 으로 곱해야 한다
                every { salesOrderMapper.findSummaries(100_000_000L * 100, 100) } returns emptyList()
                every { salesOrderMapper.countSalesOrders() } returns 0

                // when
                val page = salesOrderService.getPage(page = 100_000_000, size = 100)

                // then
                assertThat(page.items).isEmpty()
            }
        }
    }

    @Nested
    @DisplayName("findOpenLinesDueBy - 계획할 수주 줄을 읽는다")
    inner class FindOpenLinesDueBy {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 돌려준 줄을 그 순서 그대로 돌려준다`() {
                // given: 순서는 SQL 이 정한다. 서비스가 다시 섞지 않는다
                val lines = listOf(openLine(2, lineNo = 2), openLine(1, lineNo = 1))
                every { salesOrderMapper.findOpenLinesDueBy(DUE_LIMIT) } returns lines

                // when
                val found = salesOrderService.findOpenLinesDueBy(DUE_LIMIT)

                // then
                assertThat(found).isEqualTo(lines)
            }
        }
    }

    @Nested
    @DisplayName("countOpenLinesDueAfter - 납기가 멀어 남겨 둘 수주 줄을 센다")
    inner class CountOpenLinesDueAfter {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 센 수를 돌려준다`() {
                // given
                every { salesOrderMapper.countOpenLinesDueAfter(DUE_LIMIT) } returns 3

                // when
                val count = salesOrderService.countOpenLinesDueAfter(DUE_LIMIT)

                // then
                assertThat(count).isEqualTo(3)
            }
        }
    }

    @Nested
    @DisplayName("markPlanned - 수주 줄을 계획한 것으로 바꾼다")
    inner class MarkPlanned {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `OPEN 인 줄을 PLANNED 로 바꾼다`() {
                // given
                every { salesOrderMapper.updateLineStatus(7, OrderLineStatus.OPEN, OrderLineStatus.PLANNED) } returns 1

                // when
                salesOrderService.markPlanned(7)

                // then
                verify(exactly = 1) { salesOrderMapper.updateLineStatus(7, OrderLineStatus.OPEN, OrderLineStatus.PLANNED) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `OPEN 이 아닌 줄이면 받지 않는다`() {
                // given: 그 사이에 다른 곳에서 상태를 바꿨거나 없는 줄이라 고친 줄이 없다
                every { salesOrderMapper.updateLineStatus(7, OrderLineStatus.OPEN, OrderLineStatus.PLANNED) } returns 0

                // when & then
                assertThatThrownBy { salesOrderService.markPlanned(7) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(LINE_NOT_OPEN)
            }
        }
    }

    @Nested
    @DisplayName("findPlannedLinesDueBy - 보낼 수주 줄을 읽는다")
    inner class FindPlannedLinesDueBy {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 돌려준 줄을 그 순서 그대로 돌려준다`() {
                // given
                val lines = listOf(PlannedSalesOrderLineDto(8, "SO-20261123-000001", 2), PlannedSalesOrderLineDto(7, "SO-20261123-000001", 1))
                every { salesOrderMapper.findPlannedLinesDueBy(DUE_DATE) } returns lines

                // when & then
                assertThat(salesOrderService.findPlannedLinesDueBy(DUE_DATE)).isEqualTo(lines)
            }
        }
    }

    @Nested
    @DisplayName("lockLine - 수주 줄 하나를 잠그고 읽는다")
    inner class LockLine {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `잠근 줄을 돌려준다`() {
                // given
                val line = SalesOrderLine(7, 1, 1, 10, 100, DUE_DATE, OrderLineStatus.PLANNED)
                every { salesOrderMapper.findLineByIdForUpdate(7) } returns line

                // when & then
                assertThat(salesOrderService.lockLine(7)).isEqualTo(line)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 줄이면 알린다`() {
                // given
                every { salesOrderMapper.findLineByIdForUpdate(7) } returns null

                // when & then
                assertThatThrownBy { salesOrderService.lockLine(7) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(LINE_NOT_FOUND)
            }
        }
    }

    @Nested
    @DisplayName("markShipped - 수주 줄을 납품 완료로 바꾼다")
    inner class MarkShipped {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `PLANNED 인 줄을 SHIPPED 로 바꾼다`() {
                // given
                every { salesOrderMapper.updateLineStatus(7, OrderLineStatus.PLANNED, OrderLineStatus.SHIPPED) } returns 1

                // when
                salesOrderService.markShipped(7)

                // then
                verify(exactly = 1) { salesOrderMapper.updateLineStatus(7, OrderLineStatus.PLANNED, OrderLineStatus.SHIPPED) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `PLANNED 가 아닌 줄이면 받지 않는다`() {
                // given: 이미 보냈거나 취소된 줄
                every { salesOrderMapper.updateLineStatus(7, OrderLineStatus.PLANNED, OrderLineStatus.SHIPPED) } returns 0

                // when & then
                assertThatThrownBy { salesOrderService.markShipped(7) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(LINE_NOT_PLANNED)
            }
        }
    }

    @Nested
    @DisplayName("getDeliveryRisk - 납기가 가까운 줄 중 위험한 것을 본다")
    inner class GetDeliveryRisk {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `오늘부터 일곱 날 안에 부족한 줄만 위험으로 돌려주고 전체 줄 수를 함께 준다`() {
                // given: 오늘은 2026-11-23이고 매퍼는 기간 안 세 줄을 납기 순서로 준다
                every { salesOrderMapper.findDeliveryRiskLines(LocalDate.of(2026, 11, 29)) } returns listOf(
                    riskLine("SO-C", LocalDate.of(2026, 11, 22), 30, 10, 20, 0, 0),
                    riskLine("SO-B", LocalDate.of(2026, 11, 24), 50, 50, 0, 0, 0),
                    riskLine("SO-A", LocalDate.of(2026, 11, 25), 100, 60, 40, 1, 40),
                )

                // when
                val risk = salesOrderService.getDeliveryRisk(7)

                // then: DLR-01, DLR-02, DLR-03. A는 만들 예정이 있어도 예약이 모자라 위험하다
                assertThat(risk.withinDays).isEqualTo(7)
                assertThat(risk.baseDate).isEqualTo(LocalDate.of(2026, 11, 23))
                assertThat(risk.dueLimit).isEqualTo(LocalDate.of(2026, 11, 29))
                assertThat(risk.totalLineCount).isEqualTo(3)
                assertThat(risk.riskyLineCount).isEqualTo(2)
                assertThat(risk.lines.map { it.orderNo }).containsExactly("SO-C", "SO-A")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `며칠이 1보다 작거나 31보다 크면 받은 값을 담아 INVALID_REQUEST 다`() {
                // given: 따로 준비할 것이 없다

                // when & then: DLR-08
                assertThatThrownBy { salesOrderService.getDeliveryRisk(0) }
                    .isInstanceOf(BusinessException::class.java)
                    .satisfies({
                        val exception = it as BusinessException
                        assertThat(exception.errorCode).isEqualTo(INVALID_REQUEST)
                        assertThat(exception.details).containsExactly("withinDays 는 1부터 31 사이여야 합니다: 0")
                    })
                assertThatThrownBy { salesOrderService.getDeliveryRisk(32) }
                    .isInstanceOf(BusinessException::class.java)
                    .satisfies({
                        val exception = it as BusinessException
                        assertThat(exception.errorCode).isEqualTo(INVALID_REQUEST)
                        assertThat(exception.details).containsExactly("withinDays 는 1부터 31 사이여야 합니다: 32")
                    })
            }
        }

        private fun riskLine(
            orderNo: String,
            dueDate: LocalDate,
            orderQty: Long,
            reservedQty: Long,
            shortageQty: Long,
            remainingWorkOrderCount: Long,
            remainingPlannedQty: Long,
        ) = DeliveryRiskLineDto(
            orderNo, 1, "F-LH", "사이드 몰딩 LH", dueDate, orderQty, reservedQty, shortageQty,
            remainingWorkOrderCount, remainingPlannedQty,
        )
    }

    private fun stubNewOrder(
        salesOrderId: Long,
        lineIds: List<Long>,
    ) {
        every { salesOrderMapper.findNextSalesOrderId() } returns salesOrderId
        every { salesOrderMapper.findNextSalesOrderLineIds(lineIds.size) } returns lineIds
        every { salesOrderMapper.insertSalesOrder(any()) } just runs
        every { salesOrderMapper.insertSalesOrderLines(any()) } just runs
    }

    private fun order(
        customerPoNo: String? = null,
        lines: List<NewSalesOrderLineDto> = listOf(line(10, "F-LH", 2000)),
    ) = NewSalesOrderDto(customerId = 1, customerPoNo = customerPoNo, orderedAt = ORDERED_AT, lines = lines)

    private fun line(
        itemId: Long,
        itemCode: String,
        orderQty: Long,
    ) = NewSalesOrderLineDto(itemId, itemCode, orderQty, DUE_DATE)

    private fun savedLine(
        lineNo: Long,
        itemCode: String,
        orderQty: Long,
    ) = SalesOrderLineDto(lineNo, itemCode, "이름", orderQty, DUE_DATE, OrderLineStatus.OPEN)

    private fun openLine(
        salesOrderLineId: Long,
        lineNo: Long,
    ) = OpenSalesOrderLineDto(salesOrderLineId, "SO-20261123-000001", lineNo, itemId = 10, itemCode = "F-LH", orderQty = 100, dueDate = DUE_DATE)

    companion object {
        private val ORDERED_AT: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
        private val DUE_DATE: LocalDate = LocalDate.of(2026, 11, 27)
        private val DUE_LIMIT: LocalDate = LocalDate.of(2026, 12, 7)
    }
}
