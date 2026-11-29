package com.minierp.core.planning.facade

import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.planning.exception.PlanningErrorCode
import com.minierp.core.salesorder.domain.OrderLineStatus
import com.minierp.core.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.salesorder.mapper.SalesOrderMapper
import com.minierp.core.salesorder.service.SalesOrderService
import com.minierp.core.stock.fixture.StockFixture
import com.minierp.core.support.FixedClockConfiguration
import com.minierp.core.support.TestcontainersConfiguration
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.tuple
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 계획의 입구를 실제 Oracle 에서 끝까지 돌린다. API 가 없는 기능이라 이 클래스가 컨트롤러의 자리를 대신한다.
 *
 * 테스트는 시나리오(docs/domain/scenarios/planning.md)를 그대로 옮긴 것이다.
 * 계획하는 날은 멈춘 시계의 2026-11-23 월요일이고, 계획 기간(14일)의 마지막 날은 12-07 이다.
 *
 * 지금은 구현 계획(docs/plan/planning-slice.md)의 1단계다. 완제품 재고로 전부 채워지는 수주 줄만 계획하고,
 * 생산이 필요한 수주 줄은 건너뛴다. 3단계에서 생산오더와 작업지시를 만들게 되면 "실패"의 테스트들이 바뀐다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest
@Transactional
class PlanningFacadeTest {

    @Autowired
    lateinit var planningFacade: PlanningFacade

    @Autowired
    lateinit var salesOrderService: SalesOrderService

    @Autowired
    lateinit var salesOrderMapper: SalesOrderMapper

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var stockFixture: StockFixture

    private var customerId: Long = 0
    private var itemId: Long = 0

    @BeforeEach
    fun `고객 하나와 완제품 하나를 넣는다`() {
        customerId = masterFixture.고객("A사")
        itemId = masterFixture.완제품("F-LH")
    }

    @Nested
    @DisplayName("plan - 쌓인 수주 줄을 계획한다")
    inner class Plan {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `주문을 받는 것만으로는 계획되지 않는다`() {
                // given
                stockFixture.재고(itemId, onHandQty = 150)

                // when: 주문만 받고 계획을 실행하지 않는다
                val orderNo = register(line(100, dueDate = NOV_27))

                // then
                assertThat(statusOf(orderNo)).isEqualTo(OrderLineStatus.OPEN)
                assertThat(stockFixture.예약들()).isEmpty()
            }

            @Test
            fun `완제품 재고로 전부 채워지면 예약만 잡고 PLANNED 가 된다`() {
                // given
                stockFixture.재고(itemId, onHandQty = 150)
                val orderNo = register(line(100, dueDate = NOV_27))

                // when
                val result = planningFacade.plan()

                // then: 그 수주 줄 몫으로 100개가 잡히고, 쓸 수 있는 재고가 50개로 준다
                assertThat(statusOf(orderNo)).isEqualTo(OrderLineStatus.PLANNED)
                assertThat(stockFixture.예약들())
                    .extracting("orderNo", "lineNo", "itemCode", "qty", "source", "status")
                    .containsExactly(tuple(orderNo, 1L, "F-LH", 100L, "FROM_STOCK", "ACTIVE"))
                assertThat(stockFixture.쓸_수_있는_재고(itemId)).isEqualTo(50)
                // 재고로 채웠으므로 계획한 날에 준비된 것으로 본다. 늦지 않는다
                assertThat(result.planned)
                    .extracting("orderNo", "lineNo", "readyDate", "lateDays")
                    .containsExactly(tuple(orderNo, 1L, NOV_23, 0L))
                assertThat(result.skipped).isEmpty()
                assertThat(result.leftOutCount).isZero()
            }

            @Test
            fun `납기가 계획 기간보다 먼 수주 줄은 남겨 두고 그 수를 알린다`() {
                // given: 재고는 둘 다 채울 만큼 있다. 납기 하나가 석 달 뒤다
                stockFixture.재고(itemId, onHandQty = 500)
                val near = register(line(100, dueDate = NOV_27))
                val far = register(line(100, dueDate = LocalDate.of(2027, 2, 20)))

                // when
                val result = planningFacade.plan()

                // then: 먼 수주 줄은 재고가 있어도 손대지 않는다
                assertThat(statusOf(near)).isEqualTo(OrderLineStatus.PLANNED)
                assertThat(statusOf(far)).isEqualTo(OrderLineStatus.OPEN)
                assertThat(stockFixture.예약들()).extracting("orderNo").containsExactly(near)
                assertThat(result.leftOutCount).isEqualTo(1)
                assertThat(result.skipped).isEmpty()
            }

            @Test
            fun `납기가 이미 지난 수주 줄도 계획하고 며칠 늦는지 알린다`() {
                // given: 납기가 사흘 전이다
                stockFixture.재고(itemId, onHandQty = 150)
                val orderNo = register(line(100, dueDate = LocalDate.of(2026, 11, 20)))

                // when
                val result = planningFacade.plan()

                // then: 늦는다는 것은 저장하지 않는다. 수주 줄은 다른 줄과 똑같이 PLANNED 다
                assertThat(statusOf(orderNo)).isEqualTo(OrderLineStatus.PLANNED)
                assertThat(result.planned)
                    .extracting("orderNo", "readyDate", "lateDays")
                    .containsExactly(tuple(orderNo, NOV_23, 3L))
            }

            @Test
            fun `이미 계획한 수주 줄은 다시 계획하지 않는다`() {
                // given: 한 번 계획해 PLANNED 가 된 수주 줄
                stockFixture.재고(itemId, onHandQty = 150)
                register(line(100, dueDate = NOV_27))
                planningFacade.plan()

                // when
                val result = planningFacade.plan()

                // then: 예약이 두 번 잡히지 않는다
                assertThat(result.planned).isEmpty()
                assertThat(stockFixture.예약들()).hasSize(1)
                assertThat(stockFixture.쓸_수_있는_재고(itemId)).isEqualTo(50)
            }

            @Test
            fun `OPEN 인 수주 줄이 없으면 아무것도 만들지 않는다`() {
                // given: 수주가 없다
                stockFixture.재고(itemId, onHandQty = 150)

                // when
                val result = planningFacade.plan()

                // then
                assertThat(result.planned).isEmpty()
                assertThat(result.skipped).isEmpty()
                assertThat(result.leftOutCount).isZero()
                assertThat(stockFixture.예약들()).isEmpty()
            }

            @Test
            fun `납기가 이른 수주 줄이 재고를 먼저 가져간다`() {
                // given: 재고는 하나만 채울 만큼이다. 먼저 주문한 쪽의 납기가 더 늦다
                stockFixture.재고(itemId, onHandQty = 100)
                register(line(100, dueDate = LocalDate.of(2026, 12, 4)), orderedAt = NOV_20_09)
                val earlierDue = register(line(100, dueDate = NOV_27), orderedAt = NOV_21_09)

                // when
                planningFacade.plan()

                // then: 주문한 순서가 아니라 납기의 순서다
                assertThat(stockFixture.예약들()).extracting("orderNo", "qty").containsExactly(tuple(earlierDue, 100L))
                assertThat(statusOf(earlierDue)).isEqualTo(OrderLineStatus.PLANNED)
            }

            @Test
            fun `납기가 같으면 먼저 주문한 수주 줄이 재고를 먼저 가져간다`() {
                // given: 나중에 주문한 것을 먼저 넣어, 넣은 순서가 아니라 주문한 시각의 순서임을 본다
                stockFixture.재고(itemId, onHandQty = 100)
                register(line(100, dueDate = NOV_27), orderedAt = NOV_21_09)
                val orderedFirst = register(line(100, dueDate = NOV_27), orderedAt = NOV_20_09)

                // when
                planningFacade.plan()

                // then
                assertThat(stockFixture.예약들()).extracting("orderNo", "qty").containsExactly(tuple(orderedFirst, 100L))
            }

            @Test
            fun `납기와 주문한 시각이 같으면 줄 번호가 작은 수주 줄이 먼저다`() {
                // given: 한 주문서의 두 줄이 같은 품목을 100개씩 주문했다
                stockFixture.재고(itemId, onHandQty = 100)
                val orderNo = register(line(100, dueDate = NOV_27), line(100, dueDate = NOV_27))

                // when
                planningFacade.plan()

                // then
                assertThat(stockFixture.예약들()).extracting("orderNo", "lineNo", "qty").containsExactly(tuple(orderNo, 1L, 100L))
                assertThat(statusOf(orderNo, lineNo = 1)).isEqualTo(OrderLineStatus.PLANNED)
            }

            @Test
            fun `두 수주 줄이 같은 재고를 원해도 예약의 합이 재고를 넘지 않는다`() {
                // given: 재고 100개에 80개짜리 주문이 둘이다
                stockFixture.재고(itemId, onHandQty = 100)
                val first = register(line(80, dueDate = LocalDate.of(2026, 11, 26)))
                register(line(80, dueDate = NOV_27))

                // when
                planningFacade.plan()

                // then: 먼저인 수주 줄이 80개를 잡는다. 남은 20개로는 둘째를 다 채우지 못한다
                val reservations = stockFixture.예약들()
                assertThat(reservations).extracting("orderNo", "qty").contains(tuple(first, 80L))
                assertThat(reservations.sumOf { it.qty }).isLessThanOrEqualTo(100)
                assertThat(stockFixture.쓸_수_있는_재고(itemId)).isNotNegative()
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `재고로 전부 채워지지 않는 수주 줄은 건너뛰고 이유를 알린다`() {
                // given: 100개 주문에 재고가 30개다. 1단계는 생산을 계획하지 못한다
                stockFixture.재고(itemId, onHandQty = 30)
                val orderNo = register(line(100, dueDate = NOV_27))

                // when
                val result = planningFacade.plan()

                // then: 있는 30개도 잡지 않는다. 수주 줄 하나는 한 묶음이다
                assertThat(statusOf(orderNo)).isEqualTo(OrderLineStatus.OPEN)
                assertThat(stockFixture.예약들()).isEmpty()
                assertThat(stockFixture.쓸_수_있는_재고(itemId)).isEqualTo(30)
                assertThat(result.planned).isEmpty()
                assertThat(result.skipped)
                    .extracting("orderNo", "lineNo", "reason")
                    .containsExactly(tuple(orderNo, 1L, PlanningErrorCode.PRODUCTION_NOT_SUPPORTED))
            }

            @Test
            fun `이미 다른 수주 줄 몫으로 예약된 재고는 쓸 수 없다`() {
                // given: 창고에 100개가 있지만 80개는 이미 잡혀 있다. 쓸 수 있는 것은 20개다
                stockFixture.재고(itemId, onHandQty = 100, reservedQty = 80)
                val orderNo = register(line(100, dueDate = NOV_27))

                // when
                val result = planningFacade.plan()

                // then: 예약된 수가 그대로다
                assertThat(statusOf(orderNo)).isEqualTo(OrderLineStatus.OPEN)
                assertThat(stockFixture.예약된_수(itemId)).isEqualTo(80)
                assertThat(result.skipped)
                    .extracting("orderNo", "reason")
                    .containsExactly(tuple(orderNo, PlanningErrorCode.PRODUCTION_NOT_SUPPORTED))
            }

            @Test
            fun `건너뛴 수주 줄이 있어도 다른 수주 줄은 계획한다`() {
                // given: 가운데 것만 재고가 모자란다
                val otherItemId = masterFixture.완제품("F-RH", "사이드 몰딩 RH")
                stockFixture.재고(itemId, onHandQty = 200)
                stockFixture.재고(otherItemId, onHandQty = 10)
                val orderNo = register(
                    line(100, dueDate = NOV_27),
                    NewSalesOrderLineDto(otherItemId, "F-RH", 100, NOV_27),
                    line(100, dueDate = NOV_27),
                )

                // when
                val result = planningFacade.plan()

                // then
                assertThat(statusOf(orderNo, lineNo = 1)).isEqualTo(OrderLineStatus.PLANNED)
                assertThat(statusOf(orderNo, lineNo = 2)).isEqualTo(OrderLineStatus.OPEN)
                assertThat(statusOf(orderNo, lineNo = 3)).isEqualTo(OrderLineStatus.PLANNED)
                assertThat(result.planned).extracting("lineNo").containsExactly(1L, 3L)
                assertThat(result.skipped)
                    .extracting("lineNo", "reason")
                    .containsExactly(tuple(2L, PlanningErrorCode.PRODUCTION_NOT_SUPPORTED))
            }
        }
    }

    private fun register(
        vararg lines: NewSalesOrderLineDto,
        orderedAt: LocalDateTime = NOV_20_09,
    ): String = salesOrderService.register(NewSalesOrderDto(customerId, null, orderedAt, lines.toList())).orderNo

    private fun line(
        qty: Long,
        dueDate: LocalDate,
    ) = NewSalesOrderLineDto(itemId, "F-LH", qty, dueDate)

    private fun statusOf(
        orderNo: String,
        lineNo: Long = 1,
    ): OrderLineStatus = salesOrderMapper.findLinesByOrderNo(orderNo).single { it.lineNo == lineNo }.status

    companion object {
        // 계획하는 날. 멈춘 시계의 오늘이다
        private val NOV_23: LocalDate = FixedClockConfiguration.NOW.toLocalDate()
        private val NOV_27: LocalDate = LocalDate.of(2026, 11, 27)
        private val NOV_20_09: LocalDateTime = LocalDateTime.of(2026, 11, 20, 9, 0)
        private val NOV_21_09: LocalDateTime = LocalDateTime.of(2026, 11, 21, 9, 0)
    }
}
