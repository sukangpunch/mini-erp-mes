package com.minierp.core.stock.mapper

import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.salesorder.service.SalesOrderService
import com.minierp.core.stock.domain.ReservationSource
import com.minierp.core.stock.domain.ReservationStatus
import com.minierp.core.stock.domain.StockReservation
import com.minierp.core.stock.fixture.StockFixture
import com.minierp.core.support.TestcontainersConfiguration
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

    @BeforeEach
    fun `완제품 하나를 넣는다`() {
        itemId = masterFixture.완제품("F-LH")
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

                // when
                val available = stockMapper.findAvailableQty(itemId)

                // then
                assertThat(available).isEqualByComparingTo(BigDecimal(20))
            }

            @Test
            fun `재고가 등록되지 않은 품목이면 null 을 돌려준다`() {
                // given: 품목은 있지만 재고의 줄이 없다

                // when
                val available = stockMapper.findAvailableQty(itemId)

                // then
                assertThat(available).isNull()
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
                    .containsExactly(tuple(orderNo, 1L, "F-LH", 100L, "FROM_STOCK", "ACTIVE"))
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

    private fun registerOrder(): String {
        val customerId = masterFixture.고객("A사")
        val line = NewSalesOrderLineDto(itemId, "F-LH", 100, LocalDate.of(2026, 11, 27))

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

    companion object {
        private val RESERVED_AT: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
    }
}
