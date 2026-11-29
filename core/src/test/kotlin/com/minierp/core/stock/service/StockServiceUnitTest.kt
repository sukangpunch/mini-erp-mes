package com.minierp.core.stock.service

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.stock.domain.ReservationSource
import com.minierp.core.stock.domain.ReservationStatus
import com.minierp.core.stock.domain.StockReservation
import com.minierp.core.stock.exception.StockErrorCode.RESERVATION_CONTENDED
import com.minierp.core.stock.mapper.StockMapper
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
import java.math.BigDecimal
import java.time.LocalDateTime

/**
 * 재고 서비스의 로직을 매퍼 없이 확인한다. 스프링도 DB도 띄우지 않는다.
 * 충분할 때만 예약된다는 것을 SQL 이 지키는지는 StockMapperTest 가 본다.
 */
class StockServiceUnitTest {

    private val stockMapper = mockk<StockMapper>()
    private val stockService = StockService(stockMapper)

    @Nested
    @DisplayName("reserveUpTo - 창고의 재고를 있는 만큼 수주 줄 몫으로 잡는다")
    inner class ReserveUpTo {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `재고가 충분하면 원하는 만큼 잡고 예약을 남긴다`() {
                // given: 쓸 수 있는 재고가 150개다
                val saved = slot<StockReservation>()
                every { stockMapper.findAvailableQty(ITEM_ID) } returns BigDecimal(150)
                every { stockMapper.updateReservedQtyIfAvailable(ITEM_ID, 100) } returns 1
                every { stockMapper.findNextStockReservationId() } returns 55
                every { stockMapper.insertStockReservation(capture(saved)) } just runs

                // when
                val reserved = stockService.reserveUpTo(LINE_ID, ITEM_ID, 100, RESERVED_AT)

                // then: 창고에 있던 것을 잡았고, 아직 출하되지 않았다
                assertThat(reserved).isEqualTo(100)
                assertThat(saved.captured).isEqualTo(
                    StockReservation(
                        reservationId = 55,
                        salesOrderLineId = LINE_ID,
                        itemId = ITEM_ID,
                        source = ReservationSource.FROM_STOCK,
                        qty = 100,
                        status = ReservationStatus.ACTIVE,
                        reservedAt = RESERVED_AT,
                        closedAt = null,
                    ),
                )
            }

            @Test
            fun `재고가 모자라면 있는 만큼만 잡는다`() {
                // given: 쓸 수 있는 재고가 30개다
                val saved = slot<StockReservation>()
                every { stockMapper.findAvailableQty(ITEM_ID) } returns BigDecimal(30)
                every { stockMapper.updateReservedQtyIfAvailable(ITEM_ID, 30) } returns 1
                every { stockMapper.findNextStockReservationId() } returns 55
                every { stockMapper.insertStockReservation(capture(saved)) } just runs

                // when
                val reserved = stockService.reserveUpTo(LINE_ID, ITEM_ID, 100, RESERVED_AT)

                // then
                assertThat(reserved).isEqualTo(30)
                assertThat(saved.captured.qty).isEqualTo(30)
            }

            @Test
            fun `쓸 수 있는 재고가 없으면 아무것도 잡지 않고 0을 돌려준다`() {
                // given: 창고의 것이 모두 다른 수주 줄 몫으로 잡혀 있다
                every { stockMapper.findAvailableQty(ITEM_ID) } returns BigDecimal.ZERO

                // when
                val reserved = stockService.reserveUpTo(LINE_ID, ITEM_ID, 100, RESERVED_AT)

                // then: 수량이 0인 예약을 남기지 않는다
                assertThat(reserved).isZero()
                verify(exactly = 0) { stockMapper.updateReservedQtyIfAvailable(any(), any()) }
                verify(exactly = 0) { stockMapper.insertStockReservation(any()) }
            }

            @Test
            fun `재고가 등록되지 않은 품목이면 0을 돌려준다`() {
                // given: 재고의 줄이 없다
                every { stockMapper.findAvailableQty(ITEM_ID) } returns null

                // when & then
                assertThat(stockService.reserveUpTo(LINE_ID, ITEM_ID, 100, RESERVED_AT)).isZero()
                verify(exactly = 0) { stockMapper.updateReservedQtyIfAvailable(any(), any()) }
            }

            @Test
            fun `읽은 뒤에 재고가 줄었으면 다시 읽어 그만큼만 잡는다`() {
                // given: 30개로 읽었지만 잡으려는 사이에 다른 예약이 가져가 10개가 남았다
                every { stockMapper.findAvailableQty(ITEM_ID) } returnsMany listOf(BigDecimal(30), BigDecimal(10))
                every { stockMapper.updateReservedQtyIfAvailable(ITEM_ID, 30) } returns 0
                every { stockMapper.updateReservedQtyIfAvailable(ITEM_ID, 10) } returns 1
                every { stockMapper.findNextStockReservationId() } returns 55
                every { stockMapper.insertStockReservation(any()) } just runs

                // when
                val reserved = stockService.reserveUpTo(LINE_ID, ITEM_ID, 100, RESERVED_AT)

                // then: 잡지 못한 30개의 예약은 남지 않는다
                assertThat(reserved).isEqualTo(10)
                verify(exactly = 1) { stockMapper.insertStockReservation(match { it.qty == 10L }) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `수량이 0 이하면 받지 않는다`() {
                // given: 따로 준비할 것이 없다

                // when & then: 부르는 쪽의 잘못이다. DB 에 가지 않는다
                assertThatThrownBy { stockService.reserveUpTo(LINE_ID, ITEM_ID, 0, RESERVED_AT) }
                    .isInstanceOf(IllegalArgumentException::class.java)
                verify(exactly = 0) { stockMapper.findAvailableQty(any()) }
            }

            @Test
            fun `다시 읽어도 계속 잡지 못하면 업무 오류로 알린다`() {
                // given: 읽을 때마다 30개가 있다고 하지만 잡히지 않는다
                every { stockMapper.findAvailableQty(ITEM_ID) } returns BigDecimal(30)
                every { stockMapper.updateReservedQtyIfAvailable(ITEM_ID, 30) } returns 0

                // when & then: 끝없이 돌지 않는다. 업무 오류라 계획은 이 수주 줄만 건너뛴다
                assertThatThrownBy { stockService.reserveUpTo(LINE_ID, ITEM_ID, 100, RESERVED_AT) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(RESERVATION_CONTENDED)
                verify(exactly = 3) { stockMapper.updateReservedQtyIfAvailable(ITEM_ID, 30) }
                verify(exactly = 0) { stockMapper.insertStockReservation(any()) }
            }
        }
    }

    companion object {
        private const val LINE_ID = 7L
        private const val ITEM_ID = 10L
        private val RESERVED_AT: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
    }
}
