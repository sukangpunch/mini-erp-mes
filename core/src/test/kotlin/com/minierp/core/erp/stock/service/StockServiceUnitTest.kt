package com.minierp.core.erp.stock.service

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.erp.stock.domain.MovementType
import com.minierp.core.erp.stock.domain.ReservationSource
import com.minierp.core.erp.stock.domain.ReservationStatus
import com.minierp.core.erp.stock.domain.StockBalance
import com.minierp.core.erp.stock.domain.StockMovement
import com.minierp.core.erp.stock.domain.StockReservation
import com.minierp.core.erp.stock.dto.internal.ItemStockDto
import com.minierp.core.erp.stock.dto.internal.OverReservationDto
import com.minierp.core.erp.stock.dto.internal.ProductStockDto
import com.minierp.core.erp.stock.dto.internal.RecentMovementDto
import com.minierp.core.erp.stock.dto.response.ProductStockResponse
import com.minierp.core.erp.stock.exception.StockErrorCode.CORRECTION_EXCEEDS_STOCK
import com.minierp.core.erp.stock.exception.StockErrorCode.RESERVATION_CONTENDED
import com.minierp.core.erp.stock.exception.StockErrorCode.SEMI_STOCK_SHORT
import com.minierp.core.erp.stock.exception.StockErrorCode.SHIPMENT_EXCEEDS_STOCK
import com.minierp.core.erp.stock.mapper.StockMapper
import com.minierp.core.master.domain.ItemType
import io.mockk.CapturingSlot
import io.mockk.andThenJust
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import io.mockk.verifyOrder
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
    @DisplayName("getItemStock - 품목 하나의 재고와 최근 이동을 읽는다")
    inner class GetItemStock {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `재고의 줄이 있으면 창고에 있는 수, 예약된 수와 최근 이동 20 건을 돌려준다`() {
                // given
                val movement = RecentMovementDto(MovementType.PRODUCTION, BigDecimal(30), LocalDateTime.of(2026, 11, 24, 18, 0), "WO-1", null)
                every { stockMapper.findStockBalance(7) } returns StockBalance(7, BigDecimal(120), BigDecimal(50))
                every { stockMapper.findRecentMovements(7, 20) } returns listOf(movement)

                // when
                val stock = stockService.getItemStock(7)

                // then
                assertThat(stock).isEqualTo(ItemStockDto(BigDecimal(120), BigDecimal(50), listOf(movement)))
            }

            @Test
            fun `재고의 줄이 없으면 둘 다 0 이다`() {
                // given: 한 번도 들어온 적 없는 품목
                every { stockMapper.findStockBalance(7) } returns null
                every { stockMapper.findRecentMovements(7, 20) } returns emptyList()

                // when & then
                assertThat(stockService.getItemStock(7)).isEqualTo(ItemStockDto(BigDecimal.ZERO, BigDecimal.ZERO, emptyList()))
            }
        }
    }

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
    @DisplayName("receiveProduction - 생산한 양품을 재고에 넣고 생산 입고를 남긴다")
    inner class ReceiveProduction {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `양품만큼 생산 입고를 남기고 재고를 늘린다`() {
                // given
                val movement = slot<StockMovement>()
                givenMovementWrites(movement)
                every { stockMapper.addOnHandQty(ITEM_ID, 102) } just runs

                // when
                stockService.receiveProduction(ITEM_ID, goodQty = 102, WORK_ORDER_ID, RESERVED_AT)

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
            fun `재고 줄을 다른 입고가 먼저 만들어 키가 부딪히면 이미 생긴 줄에 한 번 더 더한다`() {
                // given: 처음 들어오는 품목을 두 입고가 동시에 만들려 했다
                givenMovementWrites()
                every { stockMapper.addOnHandQty(ITEM_ID, 102) } throws DuplicateKeyException("ORA-00001") andThenJust runs

                // when
                stockService.receiveProduction(ITEM_ID, goodQty = 102, WORK_ORDER_ID, RESERVED_AT)

                // then
                verify(exactly = 2) { stockMapper.addOnHandQty(ITEM_ID, 102) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `양품이 0 이하면 받지 않는다`() {
                // given: 따로 준비할 것이 없다
                // when & then: 0 인 이동은 검사 제약이 막는다. 부르는 쪽이 양품이 있을 때만 부른다
                assertThatThrownBy { stockService.receiveProduction(ITEM_ID, goodQty = 0, WORK_ORDER_ID, RESERVED_AT) }
                    .isInstanceOf(IllegalArgumentException::class.java)
                verify(exactly = 0) { stockMapper.insertStockMovement(any()) }
            }
        }
    }

    @Nested
    @DisplayName("adjustProduction - 마감 뒤에 달라진 양품만큼 정정을 남기고 재고를 맞춘다")
    inner class AdjustProduction {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `늘었으면 재고에 더하고 정정을 남긴다`() {
                // given: 늦게 온 사이클로 양품이 2개 늘었다
                val movement = slot<StockMovement>()
                givenMovementWrites(movement)
                every { stockMapper.addOnHandQty(ITEM_ID, 2) } just runs

                // when
                stockService.adjustProduction(ITEM_ID, diffQty = 2, WORK_ORDER_ID, RESERVED_AT)

                // then
                assertThat(movement.captured).extracting("movementType", "qty", "workOrderId")
                    .containsExactly(MovementType.ADJUSTMENT, BigDecimal(2), WORK_ORDER_ID)
            }

            @Test
            fun `줄었으면 다른 수주 줄 몫으로 잡힌 것이 있어도 창고에 있는 만큼에서 빼고 정정을 남긴다`() {
                // given: 늦게 온 불량으로 양품이 3개 줄었다
                val movement = slot<StockMovement>()
                givenMovementWrites(movement)
                every { stockMapper.subtractOnHandQtyIfEnough(ITEM_ID, 3) } returns 1

                // when
                stockService.adjustProduction(ITEM_ID, diffQty = -3, WORK_ORDER_ID, RESERVED_AT)

                // then: 이동에는 줄어든 대로 - 로 적는다
                assertThat(movement.captured).extracting("movementType", "qty").containsExactly(MovementType.ADJUSTMENT, BigDecimal(-3))
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `줄일 재고가 창고에 없으면 알리고 정정을 남기지 않는다`() {
                // given
                givenMovementWrites()
                every { stockMapper.subtractOnHandQtyIfEnough(ITEM_ID, 3) } returns 0

                // when & then: 부르는 쪽이 그 정정만 되돌린다(ASM-05)
                assertThatThrownBy { stockService.adjustProduction(ITEM_ID, diffQty = -3, WORK_ORDER_ID, RESERVED_AT) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(CORRECTION_EXCEEDS_STOCK)
                verify(exactly = 0) { stockMapper.insertStockMovement(any()) }
            }

            @Test
            fun `0 은 받지 않는다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThatThrownBy { stockService.adjustProduction(ITEM_ID, diffQty = 0, WORK_ORDER_ID, RESERVED_AT) }
                    .isInstanceOf(IllegalArgumentException::class.java)
            }
        }
    }

    @Nested
    @DisplayName("matchProductionReservation - 그 수주 줄 몫의 생산 예약을 목표에 맞춘다")
    inner class MatchProductionReservation {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `모자라면 모자란 만큼 생산 예약으로 더 잡는다`() {
                // given: 주간 마감으로 60개를 잡았고 이제 목표가 100개다
                val reservation = slot<StockReservation>()
                every { stockMapper.sumProductionReservedQty(LINE_ID, ITEM_ID) } returns 60
                every { stockMapper.updateReservedQtyAdd(ITEM_ID, 40) } returns 1
                every { stockMapper.findNextStockReservationId() } returns 55
                every { stockMapper.insertStockReservation(capture(reservation)) } just runs

                // when
                stockService.matchProductionReservation(LINE_ID, ITEM_ID, targetQty = 100, RESERVED_AT)

                // then
                assertThat(reservation.captured).extracting("source", "qty", "status")
                    .containsExactly(ReservationSource.FROM_PRODUCTION, 40L, ReservationStatus.ACTIVE)
            }

            @Test
            fun `넘치면 최근에 잡은 것부터 줄이고 다 줄인 줄은 푼다`() {
                // given: 60 + 40 을 잡았는데 정정으로 목표가 57개가 됐다
                every { stockMapper.sumProductionReservedQty(LINE_ID, ITEM_ID) } returns 100
                every { stockMapper.findActiveProductionReservationsForUpdate(LINE_ID, ITEM_ID) } returns listOf(reservation(56, 40), reservation(55, 60))
                every { stockMapper.releaseReservation(56, RESERVED_AT) } just runs
                every { stockMapper.updateReservationQty(55, 57) } just runs
                every { stockMapper.subtractReservedQty(ITEM_ID, 43) } just runs
                every { stockMapper.findStockBalanceForUpdate(ITEM_ID) } returns null

                // when
                stockService.matchProductionReservation(LINE_ID, ITEM_ID, targetQty = 57, RESERVED_AT)

                // then: 40 개짜리는 풀고 60 개짜리에서 3 개를 줄인다. 현재고의 예약된 수도 43 줄인다.
                // 현재고의 줄을 예약의 줄보다 먼저 잠가야 조립(현재고 → 예약)과 서로 기다리다 멈추지 않는다
                verifyOrder {
                    stockMapper.findStockBalanceForUpdate(ITEM_ID)
                    stockMapper.findActiveProductionReservationsForUpdate(LINE_ID, ITEM_ID)
                }
                verify(exactly = 1) { stockMapper.releaseReservation(56, RESERVED_AT) }
                verify(exactly = 1) { stockMapper.updateReservationQty(55, 57) }
                verify(exactly = 1) { stockMapper.subtractReservedQty(ITEM_ID, 43) }
            }

            @Test
            fun `이미 맞으면 아무것도 하지 않는다`() {
                // given
                every { stockMapper.sumProductionReservedQty(LINE_ID, ITEM_ID) } returns 100

                // when
                stockService.matchProductionReservation(LINE_ID, ITEM_ID, targetQty = 100, RESERVED_AT)

                // then
                verify(exactly = 0) { stockMapper.insertStockReservation(any()) }
                verify(exactly = 0) { stockMapper.findActiveProductionReservationsForUpdate(any(), any()) }
            }

            @Test
            fun `잡은 예약이 없으면 목표만큼 잡는다`() {
                // given
                every { stockMapper.sumProductionReservedQty(LINE_ID, ITEM_ID) } returns null
                every { stockMapper.updateReservedQtyAdd(ITEM_ID, 100) } returns 1
                every { stockMapper.findNextStockReservationId() } returns 55
                every { stockMapper.insertStockReservation(any()) } just runs

                // when
                stockService.matchProductionReservation(LINE_ID, ITEM_ID, targetQty = 100, RESERVED_AT)

                // then: 쓸 수 있는 재고를 보지 않는다. 만든 것은 그 수주 줄 몫이다(ASM-02-3)
                verify(exactly = 1) { stockMapper.updateReservedQtyAdd(ITEM_ID, 100) }
                verify(exactly = 0) { stockMapper.updateReservedQtyIfAvailable(any(), any()) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `잡혀 있는 예약만으로 줄이지 못하면 알린다`() {
                // given: 100 개 가운데 70 개는 이미 출하로 소비됐고 잡혀 있는 것은 30 개다. 목표는 50 개다
                every { stockMapper.sumProductionReservedQty(LINE_ID, ITEM_ID) } returns 100
                every { stockMapper.findActiveProductionReservationsForUpdate(LINE_ID, ITEM_ID) } returns listOf(reservation(55, 30))
                every { stockMapper.releaseReservation(55, RESERVED_AT) } just runs
                every { stockMapper.findStockBalanceForUpdate(ITEM_ID) } returns null

                // when & then: 출하된 것을 되돌릴 수는 없다
                assertThatThrownBy { stockService.matchProductionReservation(LINE_ID, ITEM_ID, targetQty = 50, RESERVED_AT) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(CORRECTION_EXCEEDS_STOCK)
                verify(exactly = 0) { stockMapper.subtractReservedQty(any(), any()) }
            }
        }
    }

    @Nested
    @DisplayName("findOnHandQty - 창고에 있는 수를 읽는다")
    inner class FindOnHandQty {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `창고에 있는 수를 돌려준다`() {
                // given
                every { stockMapper.findOnHandQty(ITEM_ID) } returns BigDecimal(60)

                // when & then
                assertThat(stockService.findOnHandQty(ITEM_ID)).isEqualTo(60L)
            }

            @Test
            fun `재고가 등록되지 않은 품목이면 0 이다`() {
                // given
                every { stockMapper.findOnHandQty(ITEM_ID) } returns null

                // when & then
                assertThat(stockService.findOnHandQty(ITEM_ID)).isZero()
            }
        }
    }

    @Nested
    @DisplayName("consumeForAssembly - 조립이 쓴 성형품을 빼고 그 수주 줄의 예약을 소비한다")
    inner class ConsumeForAssembly {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `창고에서 빼고 조립 사용을 남기고 잡아 둔 예약을 쓴 만큼 소비한다`() {
                // given: 재고에서 잡은 예약 30, 생산해서 잡은 예약 70. 100개를 썼다
                val movement = slot<StockMovement>()
                givenMovementWrites(movement)
                givenReservationWrites()
                every { stockMapper.subtractOnHandQtyIfEnough(ITEM_ID, 100) } returns 1
                every { stockMapper.findActiveReservationsForUpdate(LINE_ID, ITEM_ID) } returns
                    listOf(reservation(1, 30, ReservationSource.FROM_STOCK), reservation(2, 70))

                // when
                stockService.consumeForAssembly(LINE_ID, ITEM_ID, 100, WORK_ORDER_ID, RESERVED_AT)

                // then: 두 예약을 모두 소비하고 예약된 수를 100 줄인다
                assertThat(movement.captured).extracting("movementType", "qty", "workOrderId")
                    .containsExactly(MovementType.CONSUMPTION, BigDecimal(-100), WORK_ORDER_ID)
                verify(exactly = 1) { stockMapper.updateReservationConsumed(1, RESERVED_AT) }
                verify(exactly = 1) { stockMapper.updateReservationConsumed(2, RESERVED_AT) }
                verify(exactly = 1) { stockMapper.subtractReservedQty(ITEM_ID, 100) }
            }

            @Test
            fun `예약의 일부만 쓰면 쓴 만큼의 소비 줄과 남은 만큼의 잡아 둠 줄로 나눈다`() {
                // given: 생산해서 잡은 예약 100 가운데 60개를 썼다
                val consumed = slot<StockReservation>()
                givenMovementWrites()
                every { stockMapper.subtractOnHandQtyIfEnough(ITEM_ID, 60) } returns 1
                every { stockMapper.findActiveReservationsForUpdate(LINE_ID, ITEM_ID) } returns listOf(reservation(2, 100))
                every { stockMapper.updateReservationQty(2, 40) } just runs
                every { stockMapper.findNextStockReservationId() } returns 55
                every { stockMapper.insertStockReservation(capture(consumed)) } just runs
                every { stockMapper.subtractReservedQty(ITEM_ID, 60) } just runs

                // when
                stockService.consumeForAssembly(LINE_ID, ITEM_ID, 60, WORK_ORDER_ID, RESERVED_AT)

                // then: 합이 그대로라 사출의 예약 맞추기가 흔들리지 않는다
                verify(exactly = 1) { stockMapper.updateReservationQty(2, 40) }
                assertThat(consumed.captured).extracting("reservationId", "source", "qty", "status", "closedAt")
                    .containsExactly(55L, ReservationSource.FROM_PRODUCTION, 60L, ReservationStatus.CONSUMED, RESERVED_AT)
                verify(exactly = 0) { stockMapper.updateReservationConsumed(any(), any()) }
            }

            @Test
            fun `예약보다 많이 쓰면 예약을 다 소비하고 나머지는 남는 재고에서 쓴다`() {
                // given: 잡아 둔 예약은 98개인데 100개를 썼다
                givenMovementWrites()
                givenReservationWrites()
                every { stockMapper.subtractOnHandQtyIfEnough(ITEM_ID, 100) } returns 1
                every { stockMapper.findActiveReservationsForUpdate(LINE_ID, ITEM_ID) } returns listOf(reservation(2, 98))

                // when
                stockService.consumeForAssembly(LINE_ID, ITEM_ID, 100, WORK_ORDER_ID, RESERVED_AT)

                // then: 예약된 수는 소비한 예약만큼만 준다
                verify(exactly = 1) { stockMapper.subtractReservedQty(ITEM_ID, 98) }
            }

            @Test
            fun `잡아 둔 예약이 없으면 예약된 수는 그대로다`() {
                // given
                givenMovementWrites()
                every { stockMapper.subtractOnHandQtyIfEnough(ITEM_ID, 10) } returns 1
                every { stockMapper.findActiveReservationsForUpdate(LINE_ID, ITEM_ID) } returns emptyList()

                // when
                stockService.consumeForAssembly(LINE_ID, ITEM_ID, 10, WORK_ORDER_ID, RESERVED_AT)

                // then
                verify(exactly = 0) { stockMapper.subtractReservedQty(any(), any()) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `창고에 모자라면 알리고 아무것도 남기지 않는다`() {
                // given: 사출의 기록이 아직 마감되지 않아 장부에 모자란다
                every { stockMapper.subtractOnHandQtyIfEnough(ITEM_ID, 100) } returns 0

                // when & then
                assertThatThrownBy { stockService.consumeForAssembly(LINE_ID, ITEM_ID, 100, WORK_ORDER_ID, RESERVED_AT) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(SEMI_STOCK_SHORT)
                verify(exactly = 0) { stockMapper.insertStockMovement(any()) }
                verify(exactly = 0) { stockMapper.findActiveReservationsForUpdate(any(), any()) }
            }

            @Test
            fun `0 이하는 받지 않는다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThatThrownBy { stockService.consumeForAssembly(LINE_ID, ITEM_ID, 0, WORK_ORDER_ID, RESERVED_AT) }
                    .isInstanceOf(IllegalArgumentException::class.java)
            }
        }
    }

    @Nested
    @DisplayName("adjustAssemblyConsumption - 마감한 조립 실적의 정정으로 더 쓴 성형품을 뺀다")
    inner class AdjustAssemblyConsumption {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `조립 사용이 아니라 정정으로 남긴다`() {
                // given: 늦게 온 조립 사이클 하나로 성형품을 하나 더 썼다
                val movement = slot<StockMovement>()
                givenMovementWrites(movement)
                givenReservationWrites()
                every { stockMapper.subtractOnHandQtyIfEnough(ITEM_ID, 1) } returns 1
                every { stockMapper.findActiveReservationsForUpdate(LINE_ID, ITEM_ID) } returns listOf(reservation(2, 1))

                // when
                stockService.adjustAssemblyConsumption(LINE_ID, ITEM_ID, 1, WORK_ORDER_ID, RESERVED_AT)

                // then
                assertThat(movement.captured).extracting("movementType", "qty").containsExactly(MovementType.ADJUSTMENT, BigDecimal(-1))
                verify(exactly = 1) { stockMapper.updateReservationConsumed(2, RESERVED_AT) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `창고에 모자라면 알린다`() {
                // given
                every { stockMapper.subtractOnHandQtyIfEnough(ITEM_ID, 1) } returns 0

                // when & then
                assertThatThrownBy { stockService.adjustAssemblyConsumption(LINE_ID, ITEM_ID, 1, WORK_ORDER_ID, RESERVED_AT) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(SEMI_STOCK_SHORT)
            }
        }
    }

    @Nested
    @DisplayName("lockReservedQtyOf - 수주 줄의 품목을 잡아 둔 예약을 잠그고 더한다")
    inner class LockReservedQtyOf {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `현재고의 줄을 먼저 잠근 뒤에 잡아 둔 예약을 더한다`() {
                // given: 재고에서 잡은 98개와 생산해서 잡은 2개
                every { stockMapper.findStockBalanceForUpdate(ITEM_ID) } returns null
                every { stockMapper.findActiveReservationsForUpdate(LINE_ID, ITEM_ID) } returns
                    listOf(reservation(1, 98, ReservationSource.FROM_STOCK), reservation(2, 2))

                // when
                val reservedQty = stockService.lockReservedQtyOf(LINE_ID, ITEM_ID)

                // then: 실적의 마감과 정정도 현재고 → 예약의 순서로 잠근다
                assertThat(reservedQty).isEqualTo(100)
                verifyOrder {
                    stockMapper.findStockBalanceForUpdate(ITEM_ID)
                    stockMapper.findActiveReservationsForUpdate(LINE_ID, ITEM_ID)
                }
            }
        }
    }

    @Nested
    @DisplayName("ship - 수주 줄 몫의 완제품을 내보내고 그 예약을 소비한다")
    inner class Ship {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `창고에서 빼고 출하 이동을 남기고 잡아 둔 예약을 소비한다`() {
                // given
                val movement = slot<StockMovement>()
                givenMovementWrites(movement)
                givenReservationWrites()
                every { stockMapper.subtractOnHandQtyIfEnough(ITEM_ID, 100) } returns 1
                every { stockMapper.findActiveReservationsForUpdate(LINE_ID, ITEM_ID) } returns listOf(reservation(1, 100, ReservationSource.FROM_STOCK))

                // when
                stockService.ship(LINE_ID, ITEM_ID, 100, SHIPMENT_ID, RESERVED_AT)

                // then: 원인은 출하다
                assertThat(movement.captured).extracting("movementType", "qty", "shipmentId", "workOrderId")
                    .containsExactly(MovementType.SHIPMENT, BigDecimal(-100), SHIPMENT_ID, null)
                verify(exactly = 1) { stockMapper.updateReservationConsumed(1, RESERVED_AT) }
                verify(exactly = 1) { stockMapper.subtractReservedQty(ITEM_ID, 100) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `창고에 모자라면 알리고 아무것도 남기지 않는다`() {
                // given: 예약은 있는데 창고에서 사라졌다
                every { stockMapper.subtractOnHandQtyIfEnough(ITEM_ID, 100) } returns 0

                // when & then
                assertThatThrownBy { stockService.ship(LINE_ID, ITEM_ID, 100, SHIPMENT_ID, RESERVED_AT) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(SHIPMENT_EXCEEDS_STOCK)
                verify(exactly = 0) { stockMapper.insertStockMovement(any()) }
            }

            @Test
            fun `0 이하는 받지 않는다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThatThrownBy { stockService.ship(LINE_ID, ITEM_ID, 0, SHIPMENT_ID, RESERVED_AT) }
                    .isInstanceOf(IllegalArgumentException::class.java)
            }
        }
    }

    @Nested
    @DisplayName("findOverReservations - 예약된 수가 현재고보다 많은 품목을 읽는다")
    inner class FindOverReservations {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 읽은 예약 초과를 그대로 돌려준다`() {
                // given
                every { stockMapper.findOverReservations() } returns listOf(OverReservationDto(ITEM_ID, 2))

                // when & then
                assertThat(stockService.findOverReservations()).containsExactly(OverReservationDto(ITEM_ID, 2))
            }
        }
    }

    @Nested
    @DisplayName("getProductStocks - 완제품과 성형품의 재고를 장부 그대로 읽는다")
    inner class GetProductStocks {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `품목마다 현재고와 예약에 쓸 수 있는 수를 더해 매퍼가 준 순서대로 돌려준다`() {
                // given: INV-02-2. 성형품 103개 가운데 100개가 수주 줄 몫으로 잡혔고, 완제품은 아직 없다
                every { stockMapper.findProductStocks() } returns listOf(
                    ProductStockDto("F-BM1-LH", "벨트라인 몰딩 LH", ItemType.FINISHED, onHandQty = 0, reservedQty = 0),
                    ProductStockDto("S-BM1-LH", "벨트라인 몰딩 LH 성형품", ItemType.SEMI, onHandQty = 103, reservedQty = 100),
                )

                // when
                val stocks = stockService.getProductStocks()

                // then: 쓸 수 있는 수 = 현재고 - 예약
                assertThat(stocks).containsExactly(
                    ProductStockResponse("F-BM1-LH", "벨트라인 몰딩 LH", ItemType.FINISHED, onHandQty = 0, reservedQty = 0, availableQty = 0),
                    ProductStockResponse("S-BM1-LH", "벨트라인 몰딩 LH 성형품", ItemType.SEMI, onHandQty = 103, reservedQty = 100, availableQty = 3),
                )
            }
        }
    }

    // 생산 입고와 정정의 이동을 남기는 매퍼 호출이 늘 성공한다고 둔다
    private fun givenMovementWrites(movement: CapturingSlot<StockMovement> = slot()) {
        every { stockMapper.findNextStockMovementId() } returns 77
        every { stockMapper.insertStockMovement(capture(movement)) } just runs
    }

    // 예약을 소비하고 예약된 수를 줄이는 매퍼 호출이 늘 성공한다고 둔다
    private fun givenReservationWrites() {
        every { stockMapper.updateReservationConsumed(any(), any()) } just runs
        every { stockMapper.subtractReservedQty(any(), any()) } just runs
    }

    private fun reservation(
        reservationId: Long,
        qty: Long,
        source: ReservationSource = ReservationSource.FROM_PRODUCTION,
    ) = StockReservation(reservationId, LINE_ID, ITEM_ID, source, qty, ReservationStatus.ACTIVE, RESERVED_AT, closedAt = null)

    companion object {
        private const val LINE_ID = 7L
        private const val WORK_ORDER_ID = 41L
        private const val ITEM_ID = 10L
        private const val SHIPMENT_ID = 31L
        private val RESERVED_AT: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
    }
}
