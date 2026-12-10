package com.minierp.core.flow.facade

import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.erp.planning.exception.PlanningErrorCode.NO_SINGLE_SEMI_IN_BOM
import com.minierp.core.mes.scheduling.exception.SchedulingErrorCode.NO_EQUIPMENT_FOR_MOLD
import com.minierp.core.mes.scheduling.exception.SchedulingErrorCode.NO_SLOT_IN_WORK_CALENDAR
import com.minierp.core.mes.scheduling.exception.SchedulingErrorCode.NO_USABLE_MOLD
import com.minierp.core.erp.planning.fixture.PlanningFixture
import com.minierp.core.mes.workorder.fixture.WorkOrderFixture
import com.minierp.core.erp.planning.domain.ProductionOrder
import com.minierp.core.erp.planning.domain.ProductionOrderStatus
import com.minierp.core.erp.planning.mapper.ProductionOrderMapper
import com.minierp.core.mes.production.facade.WorkOrderResultFacade
import com.minierp.core.mes.production.fixture.ProductionFixture
import com.minierp.core.mes.production.fixture.WorkOrderRef
import com.minierp.core.mes.workorder.domain.WorkOrder
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.MOLD_BOOKED_ON_OTHER_EQUIPMENT
import com.minierp.core.mes.workorder.mapper.WorkOrderMapper
import com.minierp.core.erp.salesorder.domain.OrderLineStatus
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.mapper.SalesOrderMapper
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.stock.fixture.StockFixture
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.tuple
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 계획의 입구를 실제 Oracle 에서 끝까지 돌린다. API 가 없는 기능이라 이 클래스가 컨트롤러의 자리를 대신한다.
 * 시나리오(docs/domain/scenarios/planning.md)를 옮긴 것이고, 계획하는 날은 멈춘 시계의 2026-11-23 월요일이다.
 *
 * 롤백으로 감싸지 않는다. 계획은 수주 줄마다 따로 커밋하고 실패한 줄만 되돌리는데, 감싸면 그것을 볼 수 없다.
 * 실제로 커밋하게 두고 테스트가 끝날 때마다 넣은 것을 지운다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest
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

    @Autowired
    lateinit var planningFixture: PlanningFixture

    @Autowired
    lateinit var workOrderFixture: WorkOrderFixture

    @Autowired
    lateinit var productionFixture: ProductionFixture

    @Autowired
    lateinit var workOrderResultFacade: WorkOrderResultFacade

    @Autowired
    lateinit var productionOrderMapper: ProductionOrderMapper

    @Autowired
    lateinit var workOrderMapper: WorkOrderMapper

    private var customerId: Long = 0

    @BeforeEach
    fun `고객 하나와 넉 주의 근무 달력을 넣는다`() {
        customerId = masterFixture.고객("A사")
        masterFixture.근무_달력(NOV_23, LocalDate.of(2026, 12, 18))
    }

    @AfterEach
    fun `넣은 것을 지운다`() {
        masterFixture.계획과_기준정보를_지운다()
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
                val lh = factory()
                stockFixture.재고(lh.finishedId, onHandQty = 150)

                // when: 주문만 받고 계획을 실행하지 않는다
                val orderNo = register(lh.line(100, NOV_27))

                // then
                assertThat(statusOf(orderNo)).isEqualTo(OrderLineStatus.OPEN)
                assertThat(stockFixture.예약들()).isEmpty()
                assertThat(planningFixture.생산오더들()).isEmpty()
            }

            @Test
            fun `완제품 재고로 전부 채워지면 예약만 잡고 PLANNED 가 된다`() {
                // given
                val lh = factory()
                stockFixture.재고(lh.finishedId, onHandQty = 150)
                val orderNo = register(lh.line(100, NOV_27))

                // when
                val result = planningFacade.plan()

                // then: 만들 것이 없다. 재고로 채웠으므로 계획한 날에 준비된 것으로 본다
                assertThat(statusOf(orderNo)).isEqualTo(OrderLineStatus.PLANNED)
                assertThat(stockFixture.예약들())
                    .extracting("orderNo", "lineNo", "itemCode", "qty", "source", "status")
                    .containsExactly(tuple(orderNo, 1L, "F-LH", 100L, "FROM_STOCK", "ACTIVE"))
                assertThat(stockFixture.쓸_수_있는_재고(lh.finishedId)).isEqualTo(50)
                assertThat(planningFixture.생산오더들()).isEmpty()
                assertThat(workOrderFixture.작업지시들()).isEmpty()
                assertThat(result.planned)
                    .extracting("orderNo", "lineNo", "readyDate", "lateDays")
                    .containsExactly(tuple(orderNo, 1L, NOV_23, 0L))
                assertThat(result.skipped).isEmpty()
                assertThat(result.leftOutCount).isZero()
            }

            @Test
            fun `재고가 없으면 사출과 조립의 생산오더와 작업지시를 만든다`() {
                // given: 금형 M-01 은 2칸에 수율 98%, eq03 에서 사이클 45초다. 받침대 J-01 은 수율 100%, as01 에서 30초다
                val lh = factory()
                val orderNo = register(lh.line(100, NOV_27))

                // when
                val result = planningFacade.plan()

                // then: 조립은 100개, 사출은 100 ÷ 0.98 을 올려 2칸의 배수로 104개다. 사출의 생산오더는 조립의 것을 가리킨다
                assertThat(statusOf(orderNo)).isEqualTo(OrderLineStatus.PLANNED)
                assertThat(planningFixture.생산오더들())
                    .extracting("orderNo", "lineNo", "itemCode", "requiredQty", "plannedQty", "status", "parentItemCode")
                    .containsExactly(
                        tuple(orderNo, 1L, "F-LH", 100L, 100L, "PLANNED", null),
                        tuple(orderNo, 1L, "S-LH", 100L, 104L, "PLANNED", "F-LH"),
                    )
                // 사출은 계획한 다음 근무일(화요일)의 06시에 셋업부터, 조립은 그다음 근무일(수요일)의 06시부터다
                assertThat(workOrderFixture.작업지시들())
                    .extracting("itemCode", "equipmentCode", "moldCode", "workDate", "seqNo", "plannedQty", "plannedStartAt", "plannedEndAt", "status")
                    .containsExactly(
                        tuple("S-LH", "eq03", "M-01", day(24), 1L, 104L, at(24, 6, 0), at(24, 7, 39), "RELEASED"),
                        tuple("F-LH", "as01", "J-01", day(25), 1L, 100L, at(25, 6, 0), at(25, 7, 50), "RELEASED"),
                    )
                assertThat(stockFixture.예약들()).isEmpty()
                // 수요일 작업일에 조립이 끝나 목요일에 준비된다. 납기는 금요일이다
                assertThat(result.planned)
                    .extracting("orderNo", "lineNo", "readyDate", "lateDays")
                    .containsExactly(tuple(orderNo, 1L, day(26), 0L))
            }

            @Test
            fun `생산오더와 작업지시의 번호는 날짜와 순번으로 매긴다`() {
                // given
                val lh = factory()
                register(lh.line(100, NOV_27))

                // when
                planningFacade.plan()

                // then: 생산오더는 계획한 날, 작업지시는 작업일의 날짜다
                assertThat(planningFixture.생산오더들()).allSatisfy { assertThat(it.productionOrderNo).matches("PO-20261123-\\d{6}") }
                assertThat(workOrderFixture.작업지시들().map { it.workOrderNo })
                    .satisfiesExactly({ assertThat(it).matches("WO-20261124-\\d{6}") }, { assertThat(it).matches("WO-20261125-\\d{6}") })
            }

            @Test
            fun `완제품 재고가 모자라면 있는 만큼 예약하고 나머지를 만든다`() {
                // given
                val lh = factory()
                stockFixture.재고(lh.finishedId, onHandQty = 30)
                val orderNo = register(lh.line(100, NOV_27))

                // when
                planningFacade.plan()

                // then: 30개는 재고에서, 70개는 조립한다. 사출은 70 ÷ 0.98 = 71.4 → 72개다
                assertThat(stockFixture.예약들()).extracting("orderNo", "itemCode", "qty").containsExactly(tuple(orderNo, "F-LH", 30L))
                assertThat(planningFixture.생산오더들())
                    .extracting("itemCode", "requiredQty", "plannedQty")
                    .containsExactly(tuple("F-LH", 70L, 70L), tuple("S-LH", 70L, 72L))
            }

            @Test
            fun `성형품 재고가 있으면 그만큼 사출을 줄인다`() {
                // given
                val lh = factory()
                stockFixture.재고(lh.semiId, onHandQty = 40)
                val orderNo = register(lh.line(100, NOV_27))

                // when
                planningFacade.plan()

                // then: 성형품 40개를 이 수주 줄 몫으로 잡고 60개만 찍는다. 60 ÷ 0.98 = 61.2 → 62개다
                assertThat(stockFixture.예약들()).extracting("orderNo", "itemCode", "qty").containsExactly(tuple(orderNo, "S-LH", 40L))
                assertThat(planningFixture.생산오더들())
                    .extracting("itemCode", "requiredQty", "plannedQty")
                    .containsExactly(tuple("F-LH", 100L, 100L), tuple("S-LH", 60L, 62L))
            }

            @Test
            fun `성형품 재고로 전부 채워지면 사출 없이 조립만 한다`() {
                // given
                val lh = factory()
                stockFixture.재고(lh.semiId, onHandQty = 200)
                register(lh.line(100, NOV_27))

                // when
                val result = planningFacade.plan()

                // then: 기다릴 사출이 없으므로 조립은 계획한 다음 근무일부터다
                assertThat(stockFixture.예약들()).extracting("itemCode", "qty").containsExactly(tuple("S-LH", 100L))
                assertThat(planningFixture.생산오더들()).extracting("itemCode", "requiredQty").containsExactly(tuple("F-LH", 100L))
                assertThat(workOrderFixture.작업지시들())
                    .extracting("itemCode", "workDate", "plannedStartAt")
                    .containsExactly(tuple("F-LH", day(24), at(24, 6, 0)))
                assertThat(result.planned).extracting("readyDate").containsExactly(day(25))
            }

            @Test
            fun `두 단계의 재고를 모두 쓴다`() {
                // given
                val lh = factory()
                stockFixture.재고(lh.finishedId, onHandQty = 30)
                stockFixture.재고(lh.semiId, onHandQty = 50)
                register(lh.line(100, NOV_27))

                // when
                planningFacade.plan()

                // then: 완제품 30개와 성형품 50개를 잡고, 조립 70개와 사출 20개(20 ÷ 0.98 = 20.4 → 21 → 22)를 만든다
                assertThat(stockFixture.예약들()).extracting("itemCode", "qty").containsExactly(tuple("F-LH", 30L), tuple("S-LH", 50L))
                assertThat(planningFixture.생산오더들())
                    .extracting("itemCode", "requiredQty", "plannedQty")
                    .containsExactly(tuple("F-LH", 70L, 70L), tuple("S-LH", 20L, 22L))
            }

            @Test
            fun `이미 다른 수주 줄 몫으로 예약된 재고는 쓰지 않는다`() {
                // given: 창고에 100개가 있지만 80개는 이미 잡혀 있다
                val lh = factory()
                stockFixture.재고(lh.finishedId, onHandQty = 100, reservedQty = 80)
                register(lh.line(100, NOV_27))

                // when
                planningFacade.plan()

                // then: 쓸 수 있는 20개만 잡고 80개를 만든다
                assertThat(stockFixture.예약들()).extracting("itemCode", "qty").containsExactly(tuple("F-LH", 20L))
                assertThat(stockFixture.예약된_수(lh.finishedId)).isEqualTo(100)
                assertThat(planningFixture.생산오더들()).filteredOn { it.itemCode == "F-LH" }.extracting("requiredQty").containsExactly(80L)
            }

            @Test
            fun `두 수주 줄이 같은 재고를 원하면 예약의 합이 재고를 넘지 않는다`() {
                // given: 재고 100개에 80개짜리 주문이 둘이다
                val lh = factory()
                stockFixture.재고(lh.finishedId, onHandQty = 100)
                val first = register(lh.line(80, day(26)))
                val second = register(lh.line(80, NOV_27))

                // when
                planningFacade.plan()

                // then: 먼저인 수주 줄이 80개, 다음 수주 줄이 남은 20개를 잡고 60개를 만든다
                assertThat(stockFixture.예약들()).extracting("orderNo", "qty").containsExactly(tuple(first, 80L), tuple(second, 20L))
                assertThat(stockFixture.쓸_수_있는_재고(lh.finishedId)).isZero()
                assertThat(planningFixture.생산오더들()).filteredOn { it.itemCode == "F-LH" }
                    .extracting("orderNo", "requiredQty").containsExactly(tuple(second, 60L))
            }

            @Test
            fun `조립이 버릴 것까지 성형품을 준비한다`() {
                // given: 받침대의 수율이 99% 다
                val lh = factory(jigYield = "0.99")
                register(lh.line(100, NOV_27))

                // when
                planningFacade.plan()

                // then: 조립은 100 ÷ 0.99 = 101.01 → 102개를 지시한다. 성형품이 102개 필요하고 사출은 106개를 지시한다
                assertThat(planningFixture.생산오더들())
                    .extracting("itemCode", "requiredQty", "plannedQty")
                    .containsExactly(tuple("F-LH", 100L, 102L), tuple("S-LH", 102L, 106L))
            }

            @Test
            fun `납기가 계획 기간보다 먼 수주 줄은 남겨 두고 그 수를 알린다`() {
                // given: 재고는 둘 다 채울 만큼 있다. 납기 하나가 석 달 뒤다
                val lh = factory()
                stockFixture.재고(lh.finishedId, onHandQty = 500)
                val near = register(lh.line(100, NOV_27))
                val far = register(lh.line(100, LocalDate.of(2027, 2, 20)))

                // when
                val result = planningFacade.plan()

                // then: 먼 수주 줄은 재고가 있어도 손대지 않는다
                assertThat(statusOf(near)).isEqualTo(OrderLineStatus.PLANNED)
                assertThat(statusOf(far)).isEqualTo(OrderLineStatus.OPEN)
                assertThat(stockFixture.예약들()).extracting("orderNo").containsExactly(near)
                assertThat(result.leftOutCount).isEqualTo(1)
            }

            @Test
            fun `납기가 이미 지난 수주 줄도 계획하고 며칠 늦는지 알린다`() {
                // given: 납기가 사흘 전이다
                val lh = factory()
                stockFixture.재고(lh.finishedId, onHandQty = 150)
                val orderNo = register(lh.line(100, LocalDate.of(2026, 11, 20)))

                // when
                val result = planningFacade.plan()

                // then: 늦는다는 것은 저장하지 않는다. 수주 줄은 다른 줄과 똑같이 PLANNED 다
                assertThat(statusOf(orderNo)).isEqualTo(OrderLineStatus.PLANNED)
                assertThat(result.planned).extracting("orderNo", "readyDate", "lateDays").containsExactly(tuple(orderNo, NOV_23, 3L))
            }

            @Test
            fun `납기일의 작업일에 조립이 끝나면 하루 늦는다고 알린다`() {
                // given: 납기가 수요일이다. 사출이 화요일, 조립이 수요일 작업일이라 목요일에 준비된다
                val lh = factory()
                val orderNo = register(lh.line(100, day(25)))

                // when
                val result = planningFacade.plan()

                // then: 계획은 가장 이른 날로 그대로 한다
                assertThat(statusOf(orderNo)).isEqualTo(OrderLineStatus.PLANNED)
                assertThat(result.planned).extracting("readyDate", "lateDays").containsExactly(tuple(day(26), 1L))
            }

            @Test
            fun `이미 계획한 수주 줄은 다시 계획하지 않는다`() {
                // given: 한 번 계획해 PLANNED 가 된 수주 줄
                val lh = factory()
                register(lh.line(100, NOV_27))
                planningFacade.plan()

                // when
                val result = planningFacade.plan()

                // then: 생산오더와 작업지시가 두 번 생기지 않는다
                assertThat(result.planned).isEmpty()
                assertThat(planningFixture.생산오더들()).hasSize(2)
                assertThat(workOrderFixture.작업지시들()).hasSize(2)
            }

            @Test
            fun `OPEN 인 수주 줄이 없으면 아무것도 만들지 않는다`() {
                // given: 수주가 없다

                // when
                val result = planningFacade.plan()

                // then
                assertThat(result.planned).isEmpty()
                assertThat(result.skipped).isEmpty()
                assertThat(result.leftOutCount).isZero()
            }

            @Test
            fun `납기가 이른 수주 줄이 재고를 먼저 가져간다`() {
                // given: 재고는 하나만 채울 만큼이다. 먼저 주문한 쪽의 납기가 더 늦다
                val lh = factory()
                stockFixture.재고(lh.finishedId, onHandQty = 100)
                val laterDue = register(lh.line(100, LocalDate.of(2026, 12, 4)), orderedAt = NOV_20_09)
                val earlierDue = register(lh.line(100, NOV_27), orderedAt = NOV_21_09)

                // when
                planningFacade.plan()

                // then: 주문한 순서가 아니라 납기의 순서다. 납기가 늦은 쪽이 만들어서 채운다
                assertThat(stockFixture.예약들()).extracting("orderNo", "qty").containsExactly(tuple(earlierDue, 100L))
                assertThat(planningFixture.생산오더들()).extracting("orderNo").containsOnly(laterDue)
            }

            @Test
            fun `납기가 같으면 먼저 주문한 수주 줄이 먼저다`() {
                // given: 나중에 주문한 것을 먼저 넣어, 넣은 순서가 아니라 주문한 시각의 순서임을 본다
                val lh = factory()
                stockFixture.재고(lh.finishedId, onHandQty = 100)
                register(lh.line(100, NOV_27), orderedAt = NOV_21_09)
                val orderedFirst = register(lh.line(100, NOV_27), orderedAt = NOV_20_09)

                // when
                planningFacade.plan()

                // then
                assertThat(stockFixture.예약들()).extracting("orderNo", "qty").containsExactly(tuple(orderedFirst, 100L))
            }

            @Test
            fun `납기와 주문한 시각이 같으면 줄 번호가 작은 수주 줄이 먼저다`() {
                // given: 한 주문서의 두 줄이 같은 품목을 100개씩 주문했다
                val lh = factory()
                stockFixture.재고(lh.finishedId, onHandQty = 100)
                val orderNo = register(lh.line(100, NOV_27), lh.line(100, NOV_27))

                // when
                planningFacade.plan()

                // then
                assertThat(stockFixture.예약들()).extracting("orderNo", "lineNo", "qty").containsExactly(tuple(orderNo, 1L, 100L))
            }

            @Test
            fun `같은 금형으로 이어지는 작업은 셋업 없이 바로 시작한다`() {
                // given: 같은 품목의 주문이 둘이다
                val lh = factory()
                val first = register(lh.line(100, day(26)))
                val second = register(lh.line(100, NOV_27))

                // when
                planningFacade.plan()

                // then: 둘째는 첫째가 끝나는 07:39 에 금형을 바꾸지 않고 시작한다. 52사이클, 39분이다
                assertThat(workOrderFixture.작업지시들()).filteredOn { it.itemCode == "S-LH" }
                    .extracting("orderNo", "seqNo", "plannedStartAt", "plannedEndAt")
                    .containsExactly(tuple(first, 1L, at(24, 6, 0), at(24, 7, 39)), tuple(second, 2L, at(24, 7, 39), at(24, 8, 18)))
            }

            @Test
            fun `설비가 잡혀 있으면 더 일찍 비는 설비를 고른다`() {
                // given: eq03 은 RH 의 금형만, LH 의 금형 M-01 은 eq03 과 eq05 에 올릴 수 있다
                val eq03 = masterFixture.사출기("eq03")
                val eq05 = masterFixture.사출기("eq05")
                val as01 = masterFixture.조립기("as01")
                val rh = product("RH").withMold("M-09", eq03).withJig("J-02", as01)
                val lh = product("LH").withMold("M-01", eq03, eq05).withJig("J-01", as01)
                // RH 3,000개는 납기가 일러 먼저 계획되고 eq03 을 수요일 02:08:15 까지 쓴다
                register(rh.line(3000, day(26)))
                val lhOrder = register(lh.line(100, NOV_27))

                // when
                planningFacade.plan()

                // then
                assertThat(workOrderFixture.작업지시들()).filteredOn { it.itemCode == "S-RH" }
                    .extracting("equipmentCode", "plannedEndAt").containsExactly(tuple("eq03", at(25, 2, 8, 15)))
                assertThat(workOrderFixture.작업지시들()).filteredOn { it.itemCode == "S-LH" }
                    .extracting("orderNo", "equipmentCode", "plannedStartAt").containsExactly(tuple(lhOrder, "eq05", at(24, 6, 0)))
            }

            @Test
            fun `금형이 다른 작업에 묶여 있으면 금형이 비는 때부터이고 셋업이 없는 설비를 고른다`() {
                // given: 금형 M-01 은 한 벌이고 eq03 과 eq05 에 올릴 수 있다
                val eq03 = masterFixture.사출기("eq03")
                val eq05 = masterFixture.사출기("eq05")
                val lh = product("LH").withMold("M-01", eq03, eq05).withJig("J-01", masterFixture.조립기("as01"))
                register(lh.line(100, day(26)))
                val second = register(lh.line(100, NOV_27))

                // when
                planningFacade.plan()

                // then: eq05 는 비어 있지만 금형이 07:39 까지 eq03 에 있다. 같은 시각이면 금형이 이미 올라가 있는 eq03 이다
                assertThat(workOrderFixture.작업지시들()).filteredOn { it.itemCode == "S-LH" && it.orderNo == second }
                    .extracting("equipmentCode", "plannedStartAt").containsExactly(tuple("eq03", at(24, 7, 39)))
            }

            @Test
            fun `금형이 두 벌이면 먼저 비는 금형으로 만들고 그 금형의 수율로 계산한다`() {
                // given: M-01(수율 98%)은 eq03 에, M-02(수율 95%)는 eq05 에 올린다
                val lh = product("LH")
                    .withMold("M-01", masterFixture.사출기("eq03"), expectedYield = "0.98")
                    .withMold("M-02", masterFixture.사출기("eq05"), expectedYield = "0.95")
                    .withJig("J-01", masterFixture.조립기("as01"))
                register(lh.line(100, day(26)))
                val second = register(lh.line(100, NOV_27))

                // when
                planningFacade.plan()

                // then: 첫째는 수율이 높은 M-01 을 쓴다. 둘째는 M-01 을 기다리지 않고 비어 있는 M-02 로 100 ÷ 0.95 = 105.3 → 106개를 찍는다
                assertThat(workOrderFixture.작업지시들()).filteredOn { it.itemCode == "S-LH" }
                    .extracting("orderNo", "moldCode", "equipmentCode", "plannedQty", "plannedStartAt")
                    .contains(tuple(second, "M-02", "eq05", 106L, at(24, 6, 0)))
            }

            @Test
            fun `정비 중인 금형은 고르지 않는다`() {
                // given: 수율이 높은 M-01 이 정비 중이다
                val eq03 = masterFixture.사출기("eq03")
                val lh = product("LH")
                    .withMold("M-01", eq03, expectedYield = "0.98", inMaintenance = true)
                    .withMold("M-02", eq03, expectedYield = "0.95")
                    .withJig("J-01", masterFixture.조립기("as01"))
                register(lh.line(100, NOV_27))

                // when
                planningFacade.plan()

                // then
                assertThat(workOrderFixture.작업지시들()).filteredOn { it.itemCode == "S-LH" }
                    .extracting("moldCode", "plannedQty").containsExactly(tuple("M-02", 106L))
            }

            @Test
            fun `한 작업일을 넘으면 작업일마다의 작업지시로 나누고 조립은 마지막 사출의 다음 근무일부터다`() {
                // given: 10,000개. 사출의 지시 수량은 10,206개다
                val lh = factory()
                val orderNo = register(lh.line(10000, LocalDate.of(2026, 12, 4)))

                // when
                val result = planningFacade.plan()

                // then: 사출은 화, 수, 목요일이다. 첫날은 셋업 때문에 23시간만 생산한다
                assertThat(workOrderFixture.작업지시들()).filteredOn { it.itemCode == "S-LH" }
                    .extracting("workDate", "seqNo", "plannedQty", "plannedStartAt", "plannedEndAt")
                    .containsExactly(
                        tuple(day(24), 1L, 3680L, at(24, 6, 0), at(25, 6, 0)),
                        tuple(day(25), 1L, 3840L, at(25, 6, 0), at(26, 6, 0)),
                        tuple(day(26), 1L, 2686L, at(26, 6, 0), at(26, 22, 47, 15)),
                    )
                // 조립은 금요일부터 주말을 건너 다음 주 수요일까지다
                assertThat(workOrderFixture.작업지시들()).filteredOn { it.itemCode == "F-LH" }
                    .extracting("workDate", "plannedQty")
                    .containsExactly(
                        tuple(day(27), 2760L),
                        tuple(day(30), 2880L),
                        tuple(LocalDate.of(2026, 12, 1), 2880L),
                        tuple(LocalDate.of(2026, 12, 2), 1480L),
                    )
                assertThat(result.planned).extracting("orderNo", "readyDate", "lateDays")
                    .containsExactly(tuple(orderNo, LocalDate.of(2026, 12, 3), 0L))
            }

            @Test
            fun `쉬는 날은 건너뛴다`() {
                // given: 계획한 다음 날인 화요일이 쉬는 날이다
                val lh = factory()
                masterFixture.쉬는_날(day(24))
                register(lh.line(100, NOV_27))

                // when
                planningFacade.plan()

                // then: 사출은 수요일, 조립은 목요일이다
                assertThat(workOrderFixture.작업지시들()).extracting("itemCode", "workDate")
                    .containsExactly(tuple("S-LH", day(25)), tuple("F-LH", day(26)))
            }

            @Test
            fun `생산이 필요 없으면 금형이 없어도 계획한다`() {
                // given: 금형도 받침대도 없지만 완제품 재고로 전부 채워진다
                val lh = product("LH")
                stockFixture.재고(lh.finishedId, onHandQty = 150)
                val orderNo = register(lh.line(100, NOV_27))

                // when
                val result = planningFacade.plan()

                // then
                assertThat(statusOf(orderNo)).isEqualTo(OrderLineStatus.PLANNED)
                assertThat(result.skipped).isEmpty()
            }

            @Test
            fun `모자란 생산오더는 같은 설비와 금형으로 다음 작업일의 맨 앞에 붙이고 그 설비에 잡혀 있던 작업은 밀린다`() {
                // given: 11-23 에 LH 100개와 RH 3,543개를 계획했다. eq03 은 11-24 에 LH(M-01) 104개를 찍고 RH(M-02)로 바꿔
                // 11-25 07:15 까지 찍는다. LH 의 사출은 104개를 다 찍었지만 불량이 10개라 양품이 94개다
                val eq03 = masterFixture.사출기("eq03")
                val as01 = masterFixture.조립기("as01")
                val lh = product("LH").withMold("M-01", eq03).withJig("J-01", as01)
                val rh = product("RH").withMold("M-02", eq03).withJig("J-02", as01)
                register(lh.line(100, NOV_27), rh.line(3543, day(30)))
                planningFacade.plan()
                finishShort(productionFixture.작업지시("S-LH", day(24)))

                // when: 11-25 05:00 의 계획
                val result = planningFacade.plan(at(25, 5, 0))

                // then: 모자란 양품 6개 ÷ 0.98 을 2칸의 배수로 올려 8개를 붙인다. eq03 의 11-24 마지막 금형이 M-02 라 셋업이 있다.
                // RH 의 11-25 작업지시는 취소되고, 붙인 것 뒤에 새 번호로 다시 잡힌다. 금형을 다시 M-02 로 바꾸므로 셋업이 있다
                assertThat(result.skipped).isEmpty()
                assertThat(workOrderFixture.작업지시들().filter { it.equipmentCode == "eq03" && it.workDate == day(25) })
                    .extracting("itemCode", "seqNo", "plannedQty", "plannedStartAt", "plannedEndAt", "status")
                    .containsExactlyInAnyOrder(
                        tuple("S-RH", 1L, 200L, at(25, 6, 0), at(25, 7, 15), "CANCELLED"),
                        tuple("S-LH", 2L, 8L, at(25, 6, 0), at(25, 7, 3), "RELEASED"),
                        tuple("S-RH", 3L, 200L, at(25, 7, 3), at(25, 9, 18), "RELEASED"),
                    )
                // 조립은 옮기지 않는다. 마감은 성형품이 장부에 들어올 때까지 기다린다(ASM-02)
                assertThat(workOrderFixture.작업지시들().filter { it.itemCode == "F-LH" })
                    .extracting("workDate", "plannedStartAt", "status")
                    .containsExactly(tuple(day(25), at(25, 6, 0), "RELEASED"))
            }

            @Test
            fun `남은 1시간에 모자란 것을 다 찍을 수 있으면 붙이지 않는다`() {
                // given: LH 의 사출 104개 가운데 11-25 05:00 까지 80개를 찍었다. 남은 1시간에 최대 160개를 찍을 수 있다
                masterFixture.교대()
                val lh = factory()
                register(lh.line(100, NOV_27))
                planningFacade.plan()
                val molding = productionFixture.작업지시("S-LH", day(24))
                productionFixture.사이클(molding, count = 40, from = at(24, 7, 0))
                workOrderResultFacade.recalculate(molding.workOrderId, at(25, 5, 0))

                // when
                val result = planningFacade.plan(at(25, 5, 0))

                // then: 80 + 남은 24개면 양품 104개로 100개를 넘는다
                assertThat(result.skipped).isEmpty()
                assertThat(workOrderFixture.작업지시들()).extracting("itemCode", "workDate")
                    .containsExactly(tuple("S-LH", day(24)), tuple("F-LH", day(25)))
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `모자란 것을 붙일 자리에 금형이 다른 설비에 잡혀 있으면 그 생산오더만 건너뛰고 이유를 알린다`() {
                // given: LH 의 사출이 양품 94개로 끝났다. 금형 M-01 은 11-25 06:00 ~ 08:00 에 eq05 에 잡혀 있다
                val eq03 = masterFixture.사출기("eq03")
                val lh = product("LH").withJig("J-01", masterFixture.조립기("as01"))
                val moldId = masterFixture.금형("M-01", lh.semiId)
                masterFixture.금형을_올릴_수_있다(moldId, eq03, cycleTimeSec = "45")
                val orderNo = register(lh.line(100, NOV_27))
                planningFacade.plan()
                val eq05 = masterFixture.사출기("eq05")
                masterFixture.금형을_올릴_수_있다(moldId, eq05, cycleTimeSec = "45")
                bookMold(orderNo, lh.semiId, moldId, eq05, at(25, 6, 0), at(25, 8, 0))
                finishShort(productionFixture.작업지시("S-LH", day(24)))

                // when
                val result = planningFacade.plan(at(25, 5, 0))

                // then: eq03 에는 아무것도 붙지 않고, 다음 날 05:00 계획이 다시 본다
                assertThat(result.skipped).extracting("orderNo", "lineNo", "reason")
                    .containsExactly(tuple(orderNo, 1L, MOLD_BOOKED_ON_OTHER_EQUIPMENT))
                assertThat(workOrderFixture.작업지시들().filter { it.equipmentCode == "eq03" }).extracting("workDate")
                    .containsExactly(day(24))
            }

            @Test
            fun `쓸 수 있는 금형이 없으면 건너뛰고 그 수주 줄이 잡았던 재고를 되돌린다`() {
                // given: 금형이 정비 중인 것 하나뿐이다. 완제품 재고는 30개가 있다
                val lh = product("LH")
                    .withMold("M-01", masterFixture.사출기("eq03"), inMaintenance = true)
                    .withJig("J-01", masterFixture.조립기("as01"))
                stockFixture.재고(lh.finishedId, onHandQty = 30)
                val orderNo = register(lh.line(100, NOV_27))

                // when
                val result = planningFacade.plan()

                // then: 30개를 잡은 뒤에 실패했지만 수주 줄 하나는 한 묶음이라 예약도 남지 않는다
                assertThat(statusOf(orderNo)).isEqualTo(OrderLineStatus.OPEN)
                assertThat(stockFixture.예약들()).isEmpty()
                assertThat(stockFixture.쓸_수_있는_재고(lh.finishedId)).isEqualTo(30)
                assertThat(planningFixture.생산오더들()).isEmpty()
                assertThat(workOrderFixture.작업지시들()).isEmpty()
                assertThat(result.planned).isEmpty()
                assertThat(result.skipped).extracting("orderNo", "lineNo", "reason").containsExactly(tuple(orderNo, 1L, NO_USABLE_MOLD))
            }

            @Test
            fun `조립의 받침대가 없으면 건너뛰고 잡았던 재고를 되돌린다`() {
                // given: 사출 금형은 있지만 받침대가 없다
                val lh = product("LH").withMold("M-01", masterFixture.사출기("eq03"))
                stockFixture.재고(lh.finishedId, onHandQty = 30)
                val orderNo = register(lh.line(100, NOV_27))

                // when
                val result = planningFacade.plan()

                // then
                assertThat(statusOf(orderNo)).isEqualTo(OrderLineStatus.OPEN)
                assertThat(stockFixture.예약들()).isEmpty()
                assertThat(planningFixture.생산오더들()).isEmpty()
                assertThat(result.skipped).extracting("reason").containsExactly(NO_USABLE_MOLD)
            }

            @Test
            fun `금형을 올릴 수 있는 설비가 없으면 건너뛴다`() {
                // given: 금형은 쓸 수 있지만 어느 설비에도 올릴 수 없다
                val lh = product("LH").withMold("M-01").withJig("J-01", masterFixture.조립기("as01"))
                val orderNo = register(lh.line(100, NOV_27))

                // when
                val result = planningFacade.plan()

                // then
                assertThat(statusOf(orderNo)).isEqualTo(OrderLineStatus.OPEN)
                assertThat(result.skipped).extracting("reason").containsExactly(NO_EQUIPMENT_FOR_MOLD)
            }

            @Test
            fun `완제품의 BOM 에 성형품이 없으면 건너뛴다`() {
                // given: 완제품만 있고 무엇으로 만드는지가 등록되지 않았다
                val finishedId = masterFixture.완제품("F-XX", "등록이 덜 된 품목")
                val orderNo = register(NewSalesOrderLineDto(finishedId, "F-XX", 100, NOV_27))

                // when
                val result = planningFacade.plan()

                // then
                assertThat(statusOf(orderNo)).isEqualTo(OrderLineStatus.OPEN)
                assertThat(result.skipped).extracting("reason").containsExactly(NO_SINGLE_SEMI_IN_BOM)
            }

            @Test
            fun `근무 달력의 끝까지 자리가 없으면 건너뛰고 아무것도 남기지 않는다`() {
                // given: 근무일이 화요일 하루만 남았다. 10,000개의 사출에는 사흘이 필요하다
                val lh = factory()
                generateSequence(day(25)) { it.plusDays(1) }.takeWhile { it <= LocalDate.of(2026, 12, 18) }.forEach { masterFixture.쉬는_날(it) }
                val orderNo = register(lh.line(10000, NOV_27))

                // when
                val result = planningFacade.plan()

                // then
                assertThat(statusOf(orderNo)).isEqualTo(OrderLineStatus.OPEN)
                assertThat(planningFixture.생산오더들()).isEmpty()
                assertThat(workOrderFixture.작업지시들()).isEmpty()
                assertThat(result.skipped).extracting("reason").containsExactly(NO_SLOT_IN_WORK_CALENDAR)
            }

            @Test
            fun `건너뛴 수주 줄이 있어도 다른 수주 줄은 계획한다`() {
                // given: 가운데 줄의 품목만 BOM 이 없다
                val lh = factory()
                val unknownId = masterFixture.완제품("F-XX", "등록이 덜 된 품목")
                val orderNo = register(lh.line(100, NOV_27), NewSalesOrderLineDto(unknownId, "F-XX", 100, NOV_27), lh.line(100, NOV_27))

                // when
                val result = planningFacade.plan()

                // then
                assertThat(statusOf(orderNo, lineNo = 1)).isEqualTo(OrderLineStatus.PLANNED)
                assertThat(statusOf(orderNo, lineNo = 2)).isEqualTo(OrderLineStatus.OPEN)
                assertThat(statusOf(orderNo, lineNo = 3)).isEqualTo(OrderLineStatus.PLANNED)
                assertThat(result.planned).extracting("lineNo").containsExactly(1L, 3L)
                assertThat(result.skipped).extracting("lineNo", "reason").containsExactly(tuple(2L, NO_SINGLE_SEMI_IN_BOM))
            }
        }
    }

    /** 완제품과 그것을 만드는 성형품. */
    private inner class Product(
        val finishedId: Long,
        val semiId: Long,
        val suffix: String,
    ) {

        fun line(
            qty: Long,
            dueDate: LocalDate,
        ) = NewSalesOrderLineDto(finishedId, "F-$suffix", qty, dueDate)

        /** 성형품을 찍는 금형을 넣고 넘겨받은 사출기들에 올릴 수 있게 한다. 사이클은 45초다. */
        fun withMold(
            moldCode: String,
            vararg equipmentIds: Long,
            expectedYield: String = "0.98",
            inMaintenance: Boolean = false,
        ): Product {
            val moldId = masterFixture.금형(moldCode, semiId, expectedYield = expectedYield, inMaintenance = inMaintenance)
            equipmentIds.forEach { masterFixture.금형을_올릴_수_있다(moldId, it, cycleTimeSec = "45") }
            return this
        }

        /** 완제품을 조립하는 받침대를 넣고 조립기에 올릴 수 있게 한다. 사이클은 30초다. */
        fun withJig(
            jigCode: String,
            equipmentId: Long,
            expectedYield: String = "1",
        ): Product {
            masterFixture.금형을_올릴_수_있다(masterFixture.받침대(jigCode, finishedId, expectedYield), equipmentId, cycleTimeSec = "30")
            return this
        }
    }

    private fun product(suffix: String): Product {
        val finishedId = masterFixture.완제품("F-$suffix", "사이드 몰딩 $suffix")
        val semiId = masterFixture.반제품("S-$suffix", "사이드 몰딩 $suffix 성형품")
        masterFixture.자재명세(finishedId, semiId)
        return Product(finishedId, semiId, suffix)
    }

    /** 시나리오의 작은 공장. LH 를 금형 M-01 과 사출기 eq03 으로 찍고, 받침대 J-01 과 조립기 as01 로 조립한다. */
    private fun factory(jigYield: String = "1"): Product =
        product("LH").withMold("M-01", masterFixture.사출기("eq03")).withJig("J-01", masterFixture.조립기("as01"), jigYield)

    private fun register(
        vararg lines: NewSalesOrderLineDto,
        orderedAt: LocalDateTime = NOV_20_09,
    ): String = salesOrderService.register(NewSalesOrderDto(customerId, null, orderedAt, lines.toList())).orderNo

    // 사출 104개를 11-24 에 다 찍고 불량 10개가 나왔다. 11-25 05:00 에 다시 계산해 양품 94개로 마감한다
    private fun finishShort(molding: WorkOrderRef) {
        masterFixture.교대()
        masterFixture.불량_유형("SILVER_STREAK")
        productionFixture.사이클(molding, count = 52, from = at(24, 7, 0))
        productionFixture.불량(molding, qty = 10, detectedAt = at(24, 8, 0))
        workOrderResultFacade.recalculate(molding.workOrderId, at(25, 5, 0))
    }

    // 그 금형을 다른 설비에 잡아 둔다. 계획을 거치지 않고 생산오더와 작업지시를 직접 넣는다
    private fun bookMold(
        orderNo: String,
        semiId: Long,
        moldId: Long,
        equipmentId: Long,
        from: LocalDateTime,
        to: LocalDateTime,
    ) {
        val productionOrderId = productionOrderMapper.findNextProductionOrderId()
        productionOrderMapper.insertProductionOrder(
            ProductionOrder(
                productionOrderId, "PO-BOOKED-$productionOrderId", stockFixture.수주_줄의_번호(orderNo), null,
                semiId, 100, 104, NOV_27, ProductionOrderStatus.PLANNED,
            ),
        )
        val workOrderId = workOrderMapper.findNextWorkOrderIds(1).single()
        workOrderMapper.insertWorkOrders(
            listOf(
                WorkOrder(
                    workOrderId, "WO-BOOKED-$workOrderId", productionOrderId, equipmentId, moldId, from.toLocalDate(), seqNo = 1,
                    plannedQty = 104, plannedStartAt = from, plannedEndAt = to, WorkOrderStatus.RELEASED,
                ),
            ),
        )
    }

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

        private fun day(dayOfMonth: Int): LocalDate = LocalDate.of(2026, 11, dayOfMonth)

        private fun at(
            dayOfMonth: Int,
            hour: Int,
            minute: Int,
            second: Int = 0,
        ): LocalDateTime = LocalDateTime.of(2026, 11, dayOfMonth, hour, minute, second)
    }
}
