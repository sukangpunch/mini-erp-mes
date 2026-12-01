package com.minierp.core.stock.service

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.stock.domain.MovementType
import com.minierp.core.stock.domain.ReservationSource
import com.minierp.core.stock.domain.ReservationStatus
import com.minierp.core.stock.domain.StockMovement
import com.minierp.core.stock.domain.StockReservation
import com.minierp.core.stock.exception.StockErrorCode.RESERVATION_CONTENDED
import com.minierp.core.stock.mapper.StockMapper
import io.mockk.CapturingSlot
import io.mockk.andThenJust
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

    @Nested
    @DisplayName("receiveProduction - 생산한 양품을 재고에 넣고 그 수주 줄 몫으로 필요한 만큼 예약한다")
    inner class ReceiveProduction {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `양품만큼 생산 입고를 남기고 재고를 늘린다`() {
                // given: 필요 수량 100개에 아직 생산해서 잡은 예약이 없다
                val movement = slot<StockMovement>()
                givenStockWrites(movement)
                every { stockMapper.sumProductionReservedQty(LINE_ID, ITEM_ID) } returns null
                every { stockMapper.updateReservedQtyIfAvailable(ITEM_ID, 100) } returns 1

                // when
                stockService.receiveProduction(ITEM_ID, goodQty = 102, WORK_ORDER_ID, LINE_ID, requiredQty = 100, RESERVED_AT)

                // then
                assertThat(movement.captured).isEqualTo(
                    StockMovement(
                        movementId = 77, itemId = ITEM_ID, lotId = null, movementType = MovementType.PRODUCTION, qty = BigDecimal(102),
                        occurredAt = RESERVED_AT, purchaseOrderId = null, chargeId = null, workOrderId = WORK_ORDER_ID, shipmentId = null,
                    ),
                )
                verify(exactly = 1) { stockMapper.addOnHandQty(ITEM_ID, 102) }
            }

            @Test
            fun `필요한 만큼만 생산 예약으로 잡고 잡은 수량을 돌려준다`() {
                // given: 양품 102개, 필요 수량 100개
                val reservation = slot<StockReservation>()
                givenStockWrites(reservation = reservation)
                every { stockMapper.sumProductionReservedQty(LINE_ID, ITEM_ID) } returns null
                every { stockMapper.updateReservedQtyIfAvailable(ITEM_ID, 100) } returns 1

                // when
                val reserved = stockService.receiveProduction(ITEM_ID, goodQty = 102, WORK_ORDER_ID, LINE_ID, requiredQty = 100, RESERVED_AT)

                // then: 남은 2개는 다른 주문이 쓸 수 있다
                assertThat(reserved).isEqualTo(100)
                assertThat(reservation.captured).extracting("source", "qty", "status")
                    .containsExactly(ReservationSource.FROM_PRODUCTION, 100L, ReservationStatus.ACTIVE)
            }

            @Test
            fun `이미 생산해서 잡은 예약이 있으면 필요 수량에서 그만큼 빼고 잡는다`() {
                // given: 주간 마감으로 60개를 잡았고 야간 마감으로 44개가 들어온다
                givenStockWrites()
                every { stockMapper.sumProductionReservedQty(LINE_ID, ITEM_ID) } returns 60
                every { stockMapper.updateReservedQtyIfAvailable(ITEM_ID, 40) } returns 1

                // when & then
                assertThat(stockService.receiveProduction(ITEM_ID, goodQty = 44, WORK_ORDER_ID, LINE_ID, requiredQty = 100, RESERVED_AT)).isEqualTo(40)
            }

            @Test
            fun `양품이 필요한 만큼에 못 미치면 들어온 만큼 잡는다`() {
                // given
                givenStockWrites()
                every { stockMapper.sumProductionReservedQty(LINE_ID, ITEM_ID) } returns null
                every { stockMapper.updateReservedQtyIfAvailable(ITEM_ID, 98) } returns 1

                // when & then
                assertThat(stockService.receiveProduction(ITEM_ID, goodQty = 98, WORK_ORDER_ID, LINE_ID, requiredQty = 100, RESERVED_AT)).isEqualTo(98)
            }

            @Test
            fun `필요한 만큼을 이미 잡았으면 재고만 늘리고 예약하지 않는다`() {
                // given
                givenStockWrites()
                every { stockMapper.sumProductionReservedQty(LINE_ID, ITEM_ID) } returns 100

                // when & then
                assertThat(stockService.receiveProduction(ITEM_ID, goodQty = 4, WORK_ORDER_ID, LINE_ID, requiredQty = 100, RESERVED_AT)).isEqualTo(0)
                verify(exactly = 1) { stockMapper.addOnHandQty(ITEM_ID, 4) }
                verify(exactly = 0) { stockMapper.updateReservedQtyIfAvailable(any(), any()) }
                verify(exactly = 0) { stockMapper.insertStockReservation(any()) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `재고 줄을 다른 입고가 먼저 만들어 키가 부딪히면 이미 생긴 줄에 한 번 더 더한다`() {
                // given: 처음 들어오는 품목을 두 입고가 동시에 만들려 했다
                givenStockWrites()
                every { stockMapper.addOnHandQty(ITEM_ID, 102) } throws DuplicateKeyException("ORA-00001") andThenJust runs
                every { stockMapper.sumProductionReservedQty(LINE_ID, ITEM_ID) } returns null
                every { stockMapper.updateReservedQtyIfAvailable(ITEM_ID, 100) } returns 1

                // when
                val reserved = stockService.receiveProduction(ITEM_ID, goodQty = 102, WORK_ORDER_ID, LINE_ID, requiredQty = 100, RESERVED_AT)

                // then
                assertThat(reserved).isEqualTo(100)
                verify(exactly = 2) { stockMapper.addOnHandQty(ITEM_ID, 102) }
            }

            @Test
            fun `양품이 0 이하면 받지 않는다`() {
                // given: 따로 준비할 것이 없다
                // when & then: 0 인 이동은 검사 제약이 막는다. 부르는 쪽이 양품이 있을 때만 부른다
                assertThatThrownBy { stockService.receiveProduction(ITEM_ID, goodQty = 0, WORK_ORDER_ID, LINE_ID, requiredQty = 100, RESERVED_AT) }
                    .isInstanceOf(IllegalArgumentException::class.java)
                verify(exactly = 0) { stockMapper.insertStockMovement(any()) }
            }
        }

        // 이동과 재고와 예약을 쓰는 매퍼 호출이 늘 성공한다고 둔다
        private fun givenStockWrites(
            movement: CapturingSlot<StockMovement> = slot(),
            reservation: CapturingSlot<StockReservation> = slot(),
        ) {
            every { stockMapper.findNextStockMovementId() } returns 77
            every { stockMapper.insertStockMovement(capture(movement)) } just runs
            every { stockMapper.addOnHandQty(any(), any()) } just runs
            every { stockMapper.findNextStockReservationId() } returns 55
            every { stockMapper.insertStockReservation(capture(reservation)) } just runs
        }
    }

    companion object {
        private const val LINE_ID = 7L
        private const val WORK_ORDER_ID = 41L
        private const val ITEM_ID = 10L
        private val RESERVED_AT: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
    }
}
