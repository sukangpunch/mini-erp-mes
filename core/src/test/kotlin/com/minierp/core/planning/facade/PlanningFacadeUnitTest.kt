package com.minierp.core.planning.facade

import com.minierp.core.global.config.ClockConfig
import com.minierp.core.planning.exception.PlanningErrorCode
import com.minierp.core.salesorder.dto.internal.OpenSalesOrderLineDto
import com.minierp.core.salesorder.service.SalesOrderService
import com.minierp.core.stock.service.StockService
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import io.mockk.verifyOrder
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.tuple
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.transaction.support.TransactionOperations
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 계획의 흐름을 서비스 없이 확인한다. 스프링도 DB도 띄우지 않고, 트랜잭션은 열지 않는 것으로 바꿔 끼운다.
 * 시계를 바꿔 끼울 수 있어, 통합 테스트(PlanningFacadeTest)의 멈춘 날짜로는 볼 수 없는 경우를 여기서 본다.
 * 정말로 동작하는지는 PlanningFacadeTest 가, SQL 은 매퍼의 테스트들이 본다.
 */
class PlanningFacadeUnitTest {

    private val salesOrderService = mockk<SalesOrderService>()
    private val stockService = mockk<StockService>()

    @Nested
    @DisplayName("plan - 쌓인 수주 줄을 계획한다")
    inner class Plan {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `계획하는 날부터 14일째의 납기까지를 계획 기간으로 본다`() {
                // given: 계획하는 날은 11-23 이다
                stubLines()

                // when
                facadeAt(NOV_23_09).plan()

                // then: 계획할 줄도, 남겨 둘 줄도 12-07 을 기준으로 가른다
                verify { salesOrderService.findOpenLinesDueBy(LocalDate.of(2026, 12, 7)) }
                verify { salesOrderService.countOpenLinesDueAfter(LocalDate.of(2026, 12, 7)) }
            }

            @Test
            fun `남겨 둔 수주 줄은 납기가 가까워진 날에 계획된다`() {
                // given: 납기가 2027-02-20 인 줄. 11-23 에는 계획 기간 밖이었다
                val line = line(1, dueDate = LocalDate.of(2027, 2, 20))
                every { salesOrderService.findOpenLinesDueBy(LocalDate.of(2027, 2, 22)) } returns listOf(line)
                every { salesOrderService.countOpenLinesDueAfter(any()) } returns 0
                stubReserve(succeeds = true)

                // when: 2027-02-08 에 계획한다. 그날부터 14일째는 02-22 다
                val result = facadeAt(LocalDateTime.of(2027, 2, 8, 9, 0)).plan()

                // then
                assertThat(result.planned).extracting("lineNo").containsExactly(1L)
            }

            @Test
            fun `재고를 잡으면 줄을 PLANNED 로 바꾸고 결과에 담는다`() {
                // given
                stubLines(line(1, dueDate = NOV_27))
                stubReserve(succeeds = true)

                // when
                val result = facadeAt(NOV_23_09).plan()

                // then: 주문한 수량 전부를, 계획한 시각으로 잡는다
                verify { stockService.reserveFromStock(salesOrderLineId = 1, itemId = ITEM_ID, qty = 100, reservedAt = NOV_23_09) }
                verify { salesOrderService.markPlanned(1) }
                // 재고로 채운 줄은 계획한 날에 준비된 것으로 본다
                assertThat(result.planned)
                    .extracting("orderNo", "lineNo", "readyDate", "lateDays")
                    .containsExactly(tuple(ORDER_NO, 1L, NOV_23_09.toLocalDate(), 0L))
                assertThat(result.skipped).isEmpty()
            }

            @Test
            fun `준비되는 날이 납기보다 뒤면 그 차이만큼 늦는 것으로 담는다`() {
                // given: 납기가 사흘 전, 오늘, 나흘 뒤인 줄
                stubLines(
                    line(1, dueDate = LocalDate.of(2026, 11, 20)),
                    line(2, dueDate = LocalDate.of(2026, 11, 23)),
                    line(3, dueDate = NOV_27),
                )
                stubReserve(succeeds = true)

                // when
                val result = facadeAt(NOV_23_09).plan()

                // then: 납기일에 준비되면 늦은 것이 아니다. 일찍 준비돼도 음수가 되지 않는다
                assertThat(result.planned).extracting("lineNo", "lateDays").containsExactly(tuple(1L, 3L), tuple(2L, 0L), tuple(3L, 0L))
            }

            @Test
            fun `읽어 온 순서대로 계획한다`() {
                // given: 순서는 수주 서비스가 정해서 준다. 앞선 줄이 재고를 먼저 가져간다
                stubLines(line(5, dueDate = NOV_27), line(2, dueDate = NOV_27))
                stubReserve(succeeds = true)

                // when
                facadeAt(NOV_23_09).plan()

                // then
                verifyOrder {
                    stockService.reserveFromStock(5, any(), any(), any())
                    stockService.reserveFromStock(2, any(), any(), any())
                }
            }

            @Test
            fun `납기가 멀어 남겨 둔 수주 줄의 수를 결과에 담는다`() {
                // given
                stubLines()
                every { salesOrderService.countOpenLinesDueAfter(any()) } returns 3

                // when
                val result = facadeAt(NOV_23_09).plan()

                // then
                assertThat(result.leftOutCount).isEqualTo(3)
                assertThat(result.planned).isEmpty()
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `재고를 잡지 못한 줄은 PLANNED 로 바꾸지 않고 이유와 함께 건너뛴다`() {
                // given: 1단계는 생산을 계획하지 못한다
                stubLines(line(1, dueDate = NOV_27))
                stubReserve(succeeds = false)

                // when
                val result = facadeAt(NOV_23_09).plan()

                // then
                verify(exactly = 0) { salesOrderService.markPlanned(any()) }
                assertThat(result.planned).isEmpty()
                assertThat(result.skipped)
                    .extracting("orderNo", "lineNo", "reason")
                    .containsExactly(tuple(ORDER_NO, 1L, PlanningErrorCode.PRODUCTION_NOT_SUPPORTED))
            }

            @Test
            fun `건너뛴 줄이 있어도 그 뒤의 줄을 계획한다`() {
                // given: 첫 줄만 재고가 모자란다
                stubLines(line(1, dueDate = NOV_27), line(2, dueDate = NOV_27))
                every { stockService.reserveFromStock(1, any(), any(), any()) } returns false
                every { stockService.reserveFromStock(2, any(), any(), any()) } returns true
                every { salesOrderService.markPlanned(any()) } just runs

                // when
                val result = facadeAt(NOV_23_09).plan()

                // then
                assertThat(result.skipped).extracting("lineNo").containsExactly(1L)
                assertThat(result.planned).extracting("lineNo").containsExactly(2L)
            }

            @Test
            fun `업무 오류가 아닌 오류는 삼키지 않고 그대로 올린다`() {
                // given: DB 가 죽은 것 같은 오류. 건너뛸 일이 아니라 계획 전체가 멈춰야 한다
                stubLines(line(1, dueDate = NOV_27), line(2, dueDate = NOV_27))
                every { stockService.reserveFromStock(any(), any(), any(), any()) } throws IllegalStateException("DB 연결이 끊겼다")

                // when & then
                assertThatThrownBy { facadeAt(NOV_23_09).plan() }.isInstanceOf(IllegalStateException::class.java)
                verify(exactly = 1) { stockService.reserveFromStock(any(), any(), any(), any()) }
            }
        }
    }

    private fun facadeAt(now: LocalDateTime) = PlanningFacade(
        salesOrderService,
        stockService,
        // 트랜잭션을 열지 않고 넘겨받은 일을 그대로 실행한다
        TransactionOperations.withoutTransaction(),
        Clock.fixed(now.atZone(ClockConfig.ZONE).toInstant(), ClockConfig.ZONE),
        HORIZON_DAYS,
    )

    private fun stubLines(vararg lines: OpenSalesOrderLineDto) {
        every { salesOrderService.findOpenLinesDueBy(any()) } returns lines.toList()
        every { salesOrderService.countOpenLinesDueAfter(any()) } returns 0
    }

    private fun stubReserve(succeeds: Boolean) {
        every { stockService.reserveFromStock(any(), any(), any(), any()) } returns succeeds
        every { salesOrderService.markPlanned(any()) } just runs
    }

    private fun line(
        salesOrderLineId: Long,
        dueDate: LocalDate,
    ) = OpenSalesOrderLineDto(salesOrderLineId, ORDER_NO, lineNo = salesOrderLineId, itemId = ITEM_ID, orderQty = 100, dueDate = dueDate)

    companion object {
        private const val HORIZON_DAYS = 14L
        private const val ITEM_ID = 10L
        private const val ORDER_NO = "SO-20261120-000001"
        private val NOV_23_09: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
        private val NOV_27: LocalDate = LocalDate.of(2026, 11, 27)
    }
}
