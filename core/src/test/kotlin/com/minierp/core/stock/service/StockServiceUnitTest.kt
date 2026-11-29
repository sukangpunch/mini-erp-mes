package com.minierp.core.stock.service

import com.minierp.core.stock.domain.ReservationSource
import com.minierp.core.stock.domain.ReservationStatus
import com.minierp.core.stock.domain.StockReservation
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
import java.time.LocalDateTime

/**
 * 재고 서비스의 로직을 매퍼 없이 확인한다. 스프링도 DB도 띄우지 않는다.
 * 충분할 때만 예약된다는 것을 SQL 이 지키는지는 StockMapperTest 가 본다.
 */
class StockServiceUnitTest {

    private val stockMapper = mockk<StockMapper>()
    private val stockService = StockService(stockMapper)

    @Nested
    @DisplayName("reserveFromStock - 창고의 재고를 수주 줄 몫으로 잡는다")
    inner class ReserveFromStock {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `재고가 충분하면 예약을 남기고 참을 돌려준다`() {
                // given: 예약된 수를 늘리는 문장이 한 줄을 고쳤다
                val saved = slot<StockReservation>()
                every { stockMapper.updateReservedQtyIfAvailable(ITEM_ID, 100) } returns 1
                every { stockMapper.findNextStockReservationId() } returns 55
                every { stockMapper.insertStockReservation(capture(saved)) } just runs

                // when
                val reserved = stockService.reserveFromStock(LINE_ID, ITEM_ID, 100, RESERVED_AT)

                // then: 창고에 있던 것을 잡았고, 아직 출하되지 않았다
                assertThat(reserved).isTrue()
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
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `재고가 모자라면 예약을 남기지 않고 거짓을 돌려준다`() {
                // given: 예약된 수를 늘리는 문장이 아무 줄도 고치지 못했다
                every { stockMapper.updateReservedQtyIfAvailable(ITEM_ID, 100) } returns 0

                // when
                val reserved = stockService.reserveFromStock(LINE_ID, ITEM_ID, 100, RESERVED_AT)

                // then: 현재고의 예약된 수와 예약의 줄이 어긋나지 않게, 고치지 못했으면 넣지도 않는다
                assertThat(reserved).isFalse()
                verify(exactly = 0) { stockMapper.insertStockReservation(any()) }
            }

            @Test
            fun `수량이 0 이하면 받지 않는다`() {
                // given: 따로 준비할 것이 없다

                // when & then: 부르는 쪽의 잘못이다. DB 에 가지 않는다
                assertThatThrownBy { stockService.reserveFromStock(LINE_ID, ITEM_ID, 0, RESERVED_AT) }
                    .isInstanceOf(IllegalArgumentException::class.java)
                verify(exactly = 0) { stockMapper.updateReservedQtyIfAvailable(any(), any()) }
            }
        }
    }

    companion object {
        private const val LINE_ID = 7L
        private const val ITEM_ID = 10L
        private val RESERVED_AT: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
    }
}
