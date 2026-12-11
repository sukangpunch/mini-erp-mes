package com.minierp.core.erp.stock.mapper

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.domain.ItemType
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.production.fixture.WorkOrderSeed
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.stock.domain.MovementType
import com.minierp.core.erp.stock.domain.ReservationSource
import com.minierp.core.erp.stock.domain.ReservationStatus
import com.minierp.core.erp.stock.domain.StockMovement
import com.minierp.core.erp.stock.domain.StockReservation
import com.minierp.core.erp.stock.dto.internal.OverReservationDto
import com.minierp.core.erp.stock.fixture.StockFixture
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.tuple
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 재고를 읽고 예약하는 SQL 을 실제 Oracle 에서 확인한다.
 *
 * 가장 중요한 것은 "쓸 수 있는 재고가 충분할 때만 되는 문장"이다(시나리오 PLAN-13).
 * 읽고 나서 쓰는 두 단계로 나누면 그 사이에 다른 예약이 끼어들 수 있으므로, 조건과 고치기를 한 문장에 둔다.
 * 동시에 왔을 때의 확인은 4단계의 StockServiceConcurrencyTest 가 한다.
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class StockMapperTest {

    @Autowired
    lateinit var stockMapper: StockMapper

    @Autowired
    lateinit var salesOrderService: SalesOrderService

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var stockFixture: StockFixture

    private var itemId: Long = 0

    @Autowired
    lateinit var workOrderSeed: WorkOrderSeed

    @BeforeEach
    fun `완제품 하나를 넣는다`() {
        itemId = masterFixture.완제품("F-RH")
    }

    @Nested
    @DisplayName("findProductStocks - 완제품과 성형품의 재고를 모두 읽는다")
    inner class FindProductStocks {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `재고가 없는 품목은 0 으로 넣고 원자재는 빼며 완제품 먼저 품목 코드 순으로 읽는다`() {
                // given: INV-02. 완제품 F-RH 는 @BeforeEach 에서 넣었고 재고 줄이 없다
                masterFixture.완제품("F-AA", "앞 몰딩")
                val semiId = masterFixture.반제품("S-LH", "사이드 몰딩 LH 성형품")
                masterFixture.원자재("R-RESIN")
                stockFixture.재고(semiId, onHandQty = 103, reservedQty = 100)

                // when
                val stocks = stockMapper.findProductStocks().filter { it.itemCode in CODES }

                // then
                assertThat(stocks).extracting("itemCode", "itemName", "itemType", "onHandQty", "reservedQty").containsExactly(
                    tuple("F-AA", "앞 몰딩", ItemType.FINISHED, 0L, 0L),
                    tuple("F-RH", "사이드 몰딩 LH", ItemType.FINISHED, 0L, 0L),
                    tuple("S-LH", "사이드 몰딩 LH 성형품", ItemType.SEMI, 103L, 100L),
                )
            }
        }
    }

    @Nested
    @DisplayName("findAvailableQty - 쓸 수 있는 재고를 읽는다")
    inner class FindAvailableQty {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `현재고에서 예약된 수를 뺀 수를 돌려준다`() {
                // given
                stockFixture.재고(itemId, onHandQty = 100, reservedQty = 80)

                // when & then
                assertThat(stockMapper.findAvailableQty(itemId)).isEqualByComparingTo(BigDecimal(20))
            }

            @Test
            fun `재고가 등록되지 않은 품목이면 null 을 돌려준다`() {
                // given: 품목은 있지만 재고의 줄이 없다

                // when & then
                assertThat(stockMapper.findAvailableQty(itemId)).isNull()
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
            fun `예약과 상관없이 창고에 있는 수를 돌려준다`() {
                // given
                stockFixture.재고(itemId, onHandQty = 100, reservedQty = 80)

                // when & then
                assertThat(stockMapper.findOnHandQty(itemId)).isEqualByComparingTo(BigDecimal(100))
            }

            @Test
            fun `재고가 등록되지 않은 품목이면 null 을 돌려준다`() {
                // given: 재고를 넣지 않았다

                // when & then
                assertThat(stockMapper.findOnHandQty(itemId)).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findStockBalanceForUpdate - 품목의 재고 줄을 잠그고 읽는다")
    inner class FindStockBalanceForUpdate {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `창고에 있는 수와 예약된 수를 돌려준다`() {
                // given
                stockFixture.재고(itemId, onHandQty = 100, reservedQty = 80)

                // when & then
                val balance = stockMapper.findStockBalanceForUpdate(itemId)
                assertThat(balance?.onHandQty).isEqualByComparingTo(BigDecimal(100))
                assertThat(balance?.reservedQty).isEqualByComparingTo(BigDecimal(80))
            }

            @Test
            fun `재고가 등록되지 않은 품목이면 null 을 돌려준다`() {
                // given: 재고를 넣지 않았다

                // when & then
                assertThat(stockMapper.findStockBalanceForUpdate(itemId)).isNull()
            }
        }
    }

    @Nested
    @DisplayName("updateReservedQtyIfAvailable - 쓸 수 있는 재고가 충분할 때만 예약된 수를 늘린다")
    inner class UpdateReservedQtyIfAvailable {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `충분하면 예약된 수가 그만큼 늘고 고친 줄 수 1을 돌려준다`() {
                // given: 쓸 수 있는 재고가 150개다
                stockFixture.재고(itemId, onHandQty = 150)

                // when
                val updated = stockMapper.updateReservedQtyIfAvailable(itemId, 100)

                // then
                assertThat(updated).isEqualTo(1)
                assertThat(stockFixture.예약된_수(itemId)).isEqualTo(100)
                assertThat(stockFixture.쓸_수_있는_재고(itemId)).isEqualTo(50)
            }

            @Test
            fun `쓸 수 있는 재고와 꼭 같은 수량도 예약된다`() {
                // given: 100개 가운데 80개가 잡혀 있어 쓸 수 있는 것이 20개다
                stockFixture.재고(itemId, onHandQty = 100, reservedQty = 80)

                // when
                val updated = stockMapper.updateReservedQtyIfAvailable(itemId, 20)

                // then: 남는 것이 0이 된다
                assertThat(updated).isEqualTo(1)
                assertThat(stockFixture.쓸_수_있는_재고(itemId)).isZero()
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `하나라도 모자라면 아무것도 고치지 않고 0을 돌려준다`() {
                // given: 쓸 수 있는 것이 20개다
                stockFixture.재고(itemId, onHandQty = 100, reservedQty = 80)

                // when
                val updated = stockMapper.updateReservedQtyIfAvailable(itemId, 21)

                // then: 있는 만큼만 잡는 일은 하지 않는다
                assertThat(updated).isZero()
                assertThat(stockFixture.예약된_수(itemId)).isEqualTo(80)
            }

            @Test
            fun `재고가 등록되지 않은 품목이면 0을 돌려준다`() {
                // given: 재고의 줄이 없다

                // when
                val updated = stockMapper.updateReservedQtyIfAvailable(itemId, 1)

                // then
                assertThat(updated).isZero()
            }
        }
    }

    @Nested
    @DisplayName("updateReservedQtyAdd - 예약된 수를 조건 없이 늘린다")
    inner class UpdateReservedQtyAdd {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `쓸 수 있는 재고가 모자라도 늘리고 1 을 돌려준다`() {
                // given: 다른 주문 몫이 이미 현재고를 넘었다
                stockFixture.재고(itemId, onHandQty = 54, reservedQty = 50)

                // when
                val updated = stockMapper.updateReservedQtyAdd(itemId, 50)

                // then
                assertThat(updated).isEqualTo(1)
                assertThat(stockFixture.예약된_수(itemId)).isEqualTo(100L)
            }

            @Test
            fun `재고가 등록되지 않은 품목이면 0 을 돌려준다`() {
                // given: 재고를 넣지 않았다

                // when & then
                assertThat(stockMapper.updateReservedQtyAdd(itemId, 50)).isZero()
            }
        }
    }

    @Nested
    @DisplayName("findNextStockReservationId - 예약의 번호를 받는다")
    inner class FindNextStockReservationId {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `한 트랜잭션에서 부를 때마다 더 큰 번호를 받는다`() {
                // given: 따로 준비할 것이 없다

                // when: 사이에 넣기나 고치기가 없어, 캐시를 비우지 않으면 같은 번호가 나온다
                val first = stockMapper.findNextStockReservationId()
                val second = stockMapper.findNextStockReservationId()

                // then
                assertThat(second).isGreaterThan(first)
            }
        }
    }

    @Nested
    @DisplayName("insertStockReservation - 예약을 넣는다")
    inner class InsertStockReservation {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `넣은 예약을 읽으면 같은 내용이다`() {
                // given: 예약은 수주 줄을 가리킨다
                val orderNo = registerOrder()
                val reservation = reservation(stockFixture.수주_줄의_번호(orderNo))

                // when
                stockMapper.insertStockReservation(reservation)

                // then
                assertThat(stockFixture.예약들())
                    .extracting("orderNo", "lineNo", "itemCode", "qty", "source", "status")
                    .containsExactly(tuple(orderNo, 1L, "F-RH", 100L, "FROM_STOCK", "ACTIVE"))
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 수주 줄을 가리키면 외래 키에 걸린다`() {
                // given
                val reservation = reservation(salesOrderLineId = 999_999_999)

                // when & then
                assertThatThrownBy { stockMapper.insertStockReservation(reservation) }
                    .isInstanceOf(DataIntegrityViolationException::class.java)
            }
        }
    }

    @Nested
    @DisplayName("insertStockMovement - 재고 이동을 남긴다")
    inner class InsertStockMovement {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `작업지시를 원인으로 생산 입고를 남긴다`() {
                // given: 생산 입고는 작업지시를 가리켜야 한다(ck_stock_movement_cause)
                val workOrderId = workOrderSeed.사출_작업지시_둘().first.workOrderId

                // when
                stockMapper.insertStockMovement(productionMovement(workOrderId, qty = 102))

                // then
                assertThat(stockFixture.이동들()).extracting("itemCode", "movementType", "qty")
                    .containsExactly(tuple("F-RH", "PRODUCTION", 102L))
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `작업지시가 없는 생산 입고는 받지 않는다`() {
                // given: 따로 준비할 것이 없다
                // when & then: 원인이 없는 이동은 검사 제약이 막는다
                assertThatThrownBy { stockMapper.insertStockMovement(productionMovement(workOrderId = null, qty = 102)) }
                    .isInstanceOf(DataIntegrityViolationException::class.java)
            }
        }
    }

    @Nested
    @DisplayName("addOnHandQty - 창고에 있는 수를 늘린다")
    inner class AddOnHandQty {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `재고가 등록되지 않은 품목이면 그 수로 새로 만든다`() {
                // given: 따로 준비할 것이 없다
                // when
                stockMapper.addOnHandQty(itemId, 102)

                // then: 예약된 수는 0 이다
                assertThat(stockFixture.현재고(itemId)).isEqualTo(102L)
                assertThat(stockFixture.예약된_수(itemId)).isEqualTo(0L)
            }

            @Test
            fun `재고가 있으면 더한다`() {
                // given
                stockFixture.재고(itemId, onHandQty = 30, reservedQty = 30)

                // when
                stockMapper.addOnHandQty(itemId, 70)

                // then
                assertThat(stockFixture.현재고(itemId)).isEqualTo(100L)
                assertThat(stockFixture.예약된_수(itemId)).isEqualTo(30L)
            }
        }
    }

    @Nested
    @DisplayName("subtractOnHandQtyIfEnough - 창고에 있는 수가 충분할 때만 줄인다")
    inner class SubtractOnHandQtyIfEnough {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `다른 수주 줄 몫으로 잡힌 재고도 줄이고 1 을 돌려준다`() {
                // given: 102개가 모두 예약돼 있다. 정정은 장부를 실물에 맞춘다(RES-08-6)
                stockFixture.재고(itemId, onHandQty = 102, reservedQty = 102)

                // when & then: 예약이 현재고를 넘게 된다
                assertThat(stockMapper.subtractOnHandQtyIfEnough(itemId, 3)).isEqualTo(1)
                assertThat(stockFixture.현재고(itemId)).isEqualTo(99L)
                assertThat(stockFixture.예약된_수(itemId)).isEqualTo(102L)
            }

            @Test
            fun `창고에 그만큼이 없으면 줄이지 않고 0 을 돌려준다`() {
                // given: 이미 쓰여 2개만 남았다
                stockFixture.재고(itemId, onHandQty = 2)

                // when & then
                assertThat(stockMapper.subtractOnHandQtyIfEnough(itemId, 3)).isZero()
                assertThat(stockFixture.현재고(itemId)).isEqualTo(2L)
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
            fun `예약이 현재고를 넘는 품목과 넘친 수량만 돌려준다`() {
                // given: 넘친 품목 하나와 맞는 품목 하나
                stockFixture.재고(itemId, onHandQty = 99, reservedQty = 101)
                val otherId = masterFixture.완제품("F-CV")
                stockFixture.재고(otherId, onHandQty = 50, reservedQty = 50)

                // when & then
                assertThat(stockMapper.findOverReservations()).containsExactly(OverReservationDto(itemId, 2))
            }
        }
    }

    @Nested
    @DisplayName("subtractReservedQty - 예약된 수를 줄인다")
    inner class SubtractReservedQty {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `예약된 수만 줄이고 창고에 있는 수는 그대로다`() {
                // given
                stockFixture.재고(itemId, onHandQty = 100, reservedQty = 100)

                // when
                stockMapper.subtractReservedQty(itemId, 3)

                // then
                assertThat(stockFixture.예약된_수(itemId)).isEqualTo(97L)
                assertThat(stockFixture.현재고(itemId)).isEqualTo(100L)
            }
        }
    }

    @Nested
    @DisplayName("findActiveProductionReservationsForUpdate - 생산해서 잡아 둔 예약 가운데 잡혀 있는 것을 잠그고 읽는다")
    inner class FindActiveProductionReservationsForUpdate {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `잡혀 있는 생산 예약만 최근에 잡은 것부터 돌려준다`() {
                // given: 생산 예약 60, 40, 재고에서 잡은 예약 30, 소비된 생산 예약 5
                val lineId = stockFixture.수주_줄의_번호(registerOrder())
                val first = reservation(lineId).copy(source = ReservationSource.FROM_PRODUCTION, qty = 60)
                stockMapper.insertStockReservation(first)
                val second = reservation(lineId).copy(source = ReservationSource.FROM_PRODUCTION, qty = 40)
                stockMapper.insertStockReservation(second)
                stockMapper.insertStockReservation(reservation(lineId).copy(qty = 30))
                stockMapper.insertStockReservation(
                    reservation(lineId).copy(source = ReservationSource.FROM_PRODUCTION, qty = 5, status = ReservationStatus.CONSUMED, closedAt = RESERVED_AT),
                )

                // when & then
                assertThat(stockMapper.findActiveProductionReservationsForUpdate(lineId, itemId)).containsExactly(second, first)
            }
        }
    }

    @Nested
    @DisplayName("findActiveReservationsForUpdate - 수주 줄의 품목을 잡아 둔 예약을 쓸 순서대로 잠그고 읽는다")
    inner class FindActiveReservationsForUpdate {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `재고에서 잡은 것을 먼저, 그다음 생산해서 잡은 것을 오래된 것부터 돌려준다`() {
                // given: 생산 예약 60, 40, 재고에서 잡은 예약 30, 소비된 예약 5, 풀린 예약 7
                val lineId = stockFixture.수주_줄의_번호(registerOrder())
                val first = reservation(lineId).copy(source = ReservationSource.FROM_PRODUCTION, qty = 60)
                stockMapper.insertStockReservation(first)
                val second = reservation(lineId).copy(source = ReservationSource.FROM_PRODUCTION, qty = 40)
                stockMapper.insertStockReservation(second)
                val fromStock = reservation(lineId).copy(qty = 30)
                stockMapper.insertStockReservation(fromStock)
                stockMapper.insertStockReservation(reservation(lineId).copy(qty = 5, status = ReservationStatus.CONSUMED, closedAt = RESERVED_AT))
                stockMapper.insertStockReservation(reservation(lineId).copy(qty = 7, status = ReservationStatus.RELEASED, closedAt = RESERVED_AT))

                // when & then
                assertThat(stockMapper.findActiveReservationsForUpdate(lineId, itemId)).containsExactly(fromStock, first, second)
            }

            @Test
            fun `다른 품목의 예약은 돌려주지 않는다`() {
                // given: 같은 수주 줄이 다른 품목을 잡았다
                val lineId = stockFixture.수주_줄의_번호(registerOrder())
                stockMapper.insertStockReservation(reservation(lineId).copy(itemId = masterFixture.반제품("S-RH")))

                // when & then
                assertThat(stockMapper.findActiveReservationsForUpdate(lineId, itemId)).isEmpty()
            }
        }
    }

    @Nested
    @DisplayName("updateReservationConsumed - 예약 하나를 소비된 것으로 바꾼다")
    inner class UpdateReservationConsumed {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `소비된 상태로 바꾸고 쓴 시각을 남긴다`() {
                // given
                val lineId = stockFixture.수주_줄의_번호(registerOrder())
                val reservation = reservation(lineId).copy(source = ReservationSource.FROM_PRODUCTION, qty = 40)
                stockMapper.insertStockReservation(reservation)

                // when
                stockMapper.updateReservationConsumed(reservation.reservationId, RESERVED_AT)

                // then: 소비된 생산 예약은 그 수주 줄의 몫이었으므로 더할 때 센다
                assertThat(stockMapper.findActiveReservationsForUpdate(lineId, itemId)).isEmpty()
                assertThat(stockFixture.예약들()).extracting("status").containsExactly("CONSUMED")
                assertThat(stockMapper.sumProductionReservedQty(lineId, itemId)).isEqualTo(40L)
            }
        }
    }

    @Nested
    @DisplayName("updateReservationQty - 예약의 수량을 고친다")
    inner class UpdateReservationQty {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그 예약의 수량만 바꾼다`() {
                // given
                val lineId = stockFixture.수주_줄의_번호(registerOrder())
                val reservation = reservation(lineId).copy(source = ReservationSource.FROM_PRODUCTION, qty = 60)
                stockMapper.insertStockReservation(reservation)

                // when
                stockMapper.updateReservationQty(reservation.reservationId, 57)

                // then
                assertThat(stockFixture.예약들()).extracting("qty", "status").containsExactly(tuple(57L, "ACTIVE"))
            }
        }
    }

    @Nested
    @DisplayName("releaseReservation - 예약 하나를 푼다")
    inner class ReleaseReservation {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `풀린 상태로 바꾸고 푼 시각을 남긴다`() {
                // given
                val lineId = stockFixture.수주_줄의_번호(registerOrder())
                val reservation = reservation(lineId).copy(source = ReservationSource.FROM_PRODUCTION, qty = 40)
                stockMapper.insertStockReservation(reservation)

                // when
                stockMapper.releaseReservation(reservation.reservationId, RESERVED_AT)

                // then: 풀린 생산 예약은 더할 때 세지 않는다
                assertThat(stockFixture.예약들()).extracting("status").containsExactly("RELEASED")
                assertThat(stockMapper.sumProductionReservedQty(lineId, itemId)).isNull()
            }
        }
    }

    @Nested
    @DisplayName("sumProductionReservedQty - 수주 줄의 품목을 생산해서 잡은 예약을 더한다")
    inner class SumProductionReservedQty {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `풀린 것을 빼고 잡혀 있거나 소비된 생산 예약을 더한다`() {
                // given: 잡혀 있는 생산 예약 60, 출하로 소비된 생산 예약 40, 재고에서 잡은 예약 30, 풀린 생산 예약 5
                val lineId = stockFixture.수주_줄의_번호(registerOrder())
                stockMapper.insertStockReservation(reservation(lineId).copy(source = ReservationSource.FROM_PRODUCTION, qty = 60))
                stockMapper.insertStockReservation(
                    reservation(lineId).copy(source = ReservationSource.FROM_PRODUCTION, qty = 40, status = ReservationStatus.CONSUMED, closedAt = RESERVED_AT),
                )
                stockMapper.insertStockReservation(reservation(lineId).copy(qty = 30))
                stockMapper.insertStockReservation(
                    reservation(lineId).copy(source = ReservationSource.FROM_PRODUCTION, qty = 5, status = ReservationStatus.RELEASED, closedAt = RESERVED_AT),
                )

                // when & then
                assertThat(stockMapper.sumProductionReservedQty(lineId, itemId)).isEqualTo(100L)
            }

            @Test
            fun `생산 예약이 없으면 null 이다`() {
                // given
                val lineId = stockFixture.수주_줄의_번호(registerOrder())

                // when & then
                assertThat(stockMapper.sumProductionReservedQty(lineId, itemId)).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findStockBalance - 품목 하나의 현재고를 읽는다")
    inner class FindStockBalance {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `재고의 줄이 있으면 창고에 있는 수와 예약된 수를 돌려준다`() {
                // given
                stockFixture.재고(itemId, onHandQty = 120, reservedQty = 50)

                // when
                val balance = stockMapper.findStockBalance(itemId)

                // then
                assertThat(balance?.onHandQty).isEqualByComparingTo("120")
                assertThat(balance?.reservedQty).isEqualByComparingTo("50")
            }

            @Test
            fun `재고의 줄이 없으면 null 이다`() {
                // given: 품목만 있다
                // when & then
                assertThat(stockMapper.findStockBalance(itemId)).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findRecentMovements - 품목 하나의 최근 이동을 읽는다")
    inner class FindRecentMovements {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `늦은 것부터 정한 수만큼 작업지시 번호와 함께 돌려주고 다른 품목의 것은 뺀다`() {
                // given: 같은 품목의 생산 입고 셋이 한 시간 간격이고, 다른 품목의 이동이 하나 있다
                val (workOrder, _) = workOrderSeed.사출_작업지시_둘()
                stockMapper.insertStockMovement(productionMovement(workOrder.workOrderId, 10).copy(occurredAt = RESERVED_AT))
                stockMapper.insertStockMovement(productionMovement(workOrder.workOrderId, 20).copy(occurredAt = RESERVED_AT.plusHours(1)))
                stockMapper.insertStockMovement(productionMovement(workOrder.workOrderId, 30).copy(occurredAt = RESERVED_AT.plusHours(2)))
                val otherId = masterFixture.완제품("F-AA")
                stockMapper.insertStockMovement(productionMovement(workOrder.workOrderId, 99).copy(itemId = otherId))

                // when
                val movements = stockMapper.findRecentMovements(itemId, 2)

                // then
                assertThat(movements).extracting("movementType", "occurredAt", "shipmentNo").containsExactly(
                    tuple(MovementType.PRODUCTION, RESERVED_AT.plusHours(2), null),
                    tuple(MovementType.PRODUCTION, RESERVED_AT.plusHours(1), null),
                )
                assertThat(movements.map { it.qty.toLong() }).containsExactly(30L, 20L)
                assertThat(movements.map { it.workOrderNo }).allMatch { it != null && it.startsWith("WO-") }
            }

            @Test
            fun `이동이 없으면 빈 목록이다`() {
                // given: 품목만 있다
                // when & then
                assertThat(stockMapper.findRecentMovements(itemId, 20)).isEmpty()
            }
        }
    }

    private fun registerOrder(): String {
        val customerId = masterFixture.고객("A사")
        val line = NewSalesOrderLineDto(itemId, "F-RH", 100, LocalDate.of(2026, 11, 27))

        return salesOrderService.register(NewSalesOrderDto(customerId, null, RESERVED_AT, listOf(line))).orderNo
    }

    private fun reservation(salesOrderLineId: Long) = StockReservation(
        reservationId = stockMapper.findNextStockReservationId(),
        salesOrderLineId = salesOrderLineId,
        itemId = itemId,
        source = ReservationSource.FROM_STOCK,
        qty = 100,
        status = ReservationStatus.ACTIVE,
        reservedAt = RESERVED_AT,
        closedAt = null,
    )

    private fun productionMovement(
        workOrderId: Long?,
        qty: Long,
    ) = StockMovement(
        movementId = stockMapper.findNextStockMovementId(),
        itemId = itemId,
        lotId = null,
        movementType = MovementType.PRODUCTION,
        qty = BigDecimal(qty),
        occurredAt = RESERVED_AT,
        purchaseOrderId = null,
        chargeId = null,
        workOrderId = workOrderId,
        shipmentId = null,
    )

    companion object {
        private val RESERVED_AT: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)

        // 다른 테스트가 남긴 품목이 있어도 이 테스트가 넣은 것만 본다
        private val CODES = setOf("F-AA", "F-RH", "S-LH", "R-RESIN")
    }
}
