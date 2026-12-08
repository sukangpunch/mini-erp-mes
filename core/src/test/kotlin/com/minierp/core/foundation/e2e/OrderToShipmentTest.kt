package com.minierp.core.foundation.e2e

import com.jayway.jsonpath.JsonPath.read
import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.flow.facade.PlanningFacade
import com.minierp.core.erp.planning.fixture.PlanningFixture
import com.minierp.core.mes.workorder.fixture.WorkOrderFixture
import com.minierp.core.mes.production.facade.ProductionResultFacade
import com.minierp.core.mes.production.fixture.ProductionFixture
import com.minierp.core.erp.shipment.dto.internal.ShortLineDto
import com.minierp.core.erp.shipment.facade.ShipmentFacade
import com.minierp.core.erp.shipment.fixture.ShipmentFixture
import com.minierp.core.erp.stock.fixture.StockFixture
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.tuple
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.assertj.MockMvcTester
import org.springframework.test.web.servlet.assertj.MvcTestResult
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 수주 한 건이 등록부터 출하까지 이어지는지 실제 Oracle 에서 끝까지 돌린다.
 * 시나리오(docs/domain/scenarios/order-to-shipment.md)의 E2E-01, E2E-02 를 옮긴 것이다.
 *
 * 중간의 상태를 준비 데이터로 넣지 않는다. 기준정보와 설비가 보냈을 기록(사이클, 불량)만 넣고 나머지는 입구가 만든 것을 받는다.
 * 입구들이 건마다 따로 커밋하므로 롤백으로 감싸지 않고 끝난 뒤에 지운다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest
@AutoConfigureMockMvc
class OrderToShipmentTest {

    @Autowired
    lateinit var mvc: MockMvcTester

    @Autowired
    lateinit var planningFacade: PlanningFacade

    @Autowired
    lateinit var productionResultFacade: ProductionResultFacade

    @Autowired
    lateinit var shipmentFacade: ShipmentFacade

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var planningFixture: PlanningFixture

    @Autowired
    lateinit var workOrderFixture: WorkOrderFixture

    @Autowired
    lateinit var productionFixture: ProductionFixture

    @Autowired
    lateinit var stockFixture: StockFixture

    @Autowired
    lateinit var shipmentFixture: ShipmentFixture

    private var customerId: Long = 0
    private var finishedId: Long = 0
    private var semiId: Long = 0

    @BeforeEach
    fun `작은 공장과 교대를 넣는다`() {
        customerId = masterFixture.고객("A사")
        finishedId = masterFixture.완제품("F-LH")
        semiId = masterFixture.반제품("S-LH")
        masterFixture.자재명세(finishedId, semiId)
        masterFixture.금형을_올릴_수_있다(masterFixture.금형("M-01", semiId), masterFixture.사출기("eq03"), cycleTimeSec = "45")
        masterFixture.금형을_올릴_수_있다(masterFixture.받침대("J-01", finishedId), masterFixture.조립기("as01"), cycleTimeSec = "30")
        masterFixture.근무_달력(FixedClockConfiguration.NOW.toLocalDate(), LocalDate.of(2026, 12, 18))
        masterFixture.교대()
        masterFixture.불량_유형("SILVER_STREAK", "은줄")
    }

    @AfterEach
    fun `넣은 것을 지운다`() {
        masterFixture.계획과_기준정보를_지운다()
    }

    @Test
    fun `재고 없이 들어온 주문 하나가 계획, 사출, 조립을 거쳐 납기일에 출하된다`() {
        // given: 창고는 비어 있다. A사가 F-LH 100개를 납기 12-04 로 주문한다
        val orderNo = order()
        assertThat(lineStatus(orderNo)).isEqualTo("OPEN")

        // when: 11-23 월. 계획한다
        planningFacade.plan()

        // then: 조립 100개와 사출 104개(100 ÷ 0.98 올림을 캐비티 2에 맞춤). 조립은 사출 다음 근무일이다
        assertThat(planningFixture.생산오더들()).extracting("itemCode", "requiredQty", "plannedQty")
            .containsExactlyInAnyOrder(tuple("F-LH", 100L, 100L), tuple("S-LH", 100L, 104L))
        assertThat(workOrderFixture.작업지시들()).extracting("itemCode", "workDate", "plannedQty")
            .containsExactlyInAnyOrder(tuple("S-LH", LocalDate.of(2026, 11, 24), 104L), tuple("F-LH", LocalDate.of(2026, 11, 25), 100L))
        assertThat(lineStatus(orderNo)).isEqualTo("PLANNED")

        // when: 11-24 화. 사출기가 52번 찍고 검사가 불량 2개를 찾는다. 매분 도는 계산이 돈다
        mold(defectQty = 2)

        // then: 양품 102 로 마감된다. 들어온 성형품 중 필요한 100개만 A사 몫이다
        assertThat(productionFixture.실적들()).extracting("itemCode", "producedQty", "defectQty", "goodQty", "status")
            .containsExactly(tuple("S-LH", 104L, 2L, 102L, "CLOSED"))
        assertThat(stockFixture.현재고(semiId)).isEqualTo(102L)
        assertThat(stockFixture.예약된_수(semiId)).isEqualTo(100L)
        assertThat(productionOrderStatus("S-LH")).isEqualTo("COMPLETED")

        // when: 11-25 수. 조립기가 100개를 조립하고 매분 도는 계산이 돈다
        assemble(qty = 100, recalculateAt = at(11, 25, 7, 0))

        // then: 완제품 100개가 A사 몫으로 들어오고 쓴 성형품 100개가 빠진다
        assertThat(stockFixture.현재고(finishedId)).isEqualTo(100L)
        assertThat(stockFixture.예약된_수(finishedId)).isEqualTo(100L)
        assertThat(stockFixture.현재고(semiId)).isEqualTo(2L)
        assertThat(stockFixture.예약된_수(semiId)).isZero()
        assertThat(productionOrderStatus("F-LH")).isEqualTo("COMPLETED")

        // when: 12-04 금. 납기일에 출하한다
        val shipped = shipmentFacade.shipDue(at(12, 4, 10, 0))

        // then: 100개를 한 번에 보내고 수주 줄은 납품 완료다. 넉넉히 찍은 성형품 2개만 누구 몫도 아닌 채로 남는다
        assertThat(shipped.shipped).extracting("orderNo", "qty").containsExactly(tuple(orderNo, 100L))
        assertThat(shipped.short).isEmpty()
        assertThat(shipped.failed).isEmpty()
        assertThat(shipmentFixture.출하들()).extracting("orderNo", "qty").containsExactly(tuple(orderNo, 100L))
        assertThat(stockFixture.이동들()).extracting("itemCode", "movementType", "qty").containsExactly(
            tuple("S-LH", "PRODUCTION", 102L),
            tuple("F-LH", "PRODUCTION", 100L),
            tuple("S-LH", "CONSUMPTION", -100L),
            tuple("F-LH", "SHIPMENT", -100L),
        )
        assertThat(stockFixture.예약들()).extracting("itemCode", "qty", "status")
            .containsExactlyInAnyOrder(tuple("S-LH", 100L, "CONSUMED"), tuple("F-LH", 100L, "CONSUMED"))
        assertThat(stockFixture.현재고(finishedId)).isZero()
        assertThat(stockFixture.쓸_수_있는_재고(semiId)).isEqualTo(2L)
        assertThat(lineStatus(orderNo)).isEqualTo("SHIPPED")
    }

    @Test
    fun `양품이 모자라면 채우는 작업지시가 생기지 않아 출하일까지 모자란 채로 멈춘다`() {
        // given: E2E-01 과 같은 주문을 계획했다
        val orderNo = order()
        planningFacade.plan()

        // when: 11-24 화. 불량이 6개라 양품이 98개다
        mold(defectQty = 6)

        // then: 지시한 만큼 찍었으므로 작업지시는 끝나고, 들어온 98개는 모두 A사 몫이다. 생산오더는 2개가 모자란 채로 남는다
        assertThat(productionFixture.실적들()).extracting("itemCode", "goodQty", "status")
            .containsExactly(tuple("S-LH", 98L, "CLOSED"))
        assertThat(stockFixture.현재고(semiId)).isEqualTo(98L)
        assertThat(stockFixture.예약된_수(semiId)).isEqualTo(98L)
        assertThat(productionOrderStatus("S-LH")).isEqualTo("IN_PROGRESS")
        assertThat(productionResultFacade.findShortageQty(productionFixture.생산오더("S-LH"))).isEqualTo(2L)

        // when: 다시 계획해도. 계획은 멈춘 시계(11-23)로 돈다. 계획은 아직 계획되지 않은 수주 줄만 보므로 날짜와 관계없이 이 줄을 다시 잡지 않는다
        planningFacade.plan()

        // then: 모자란 2개를 채우는 작업지시는 생기지 않는다(RES-09)
        assertThat(planningFixture.생산오더들()).hasSize(2)
        assertThat(workOrderFixture.작업지시들()).hasSize(2)

        // when: 11-25 수. 성형품이 98개뿐이라 98개만 조립한다. 작업일이 끝난 뒤 매분 도는 계산이 돈다
        assemble(qty = 98, recalculateAt = at(11, 26, 7, 0))

        // then: 작업일이 끝나 98개로 마감된다. 조립 생산오더도 2개가 모자란다
        assertThat(stockFixture.현재고(finishedId)).isEqualTo(98L)
        assertThat(stockFixture.예약된_수(finishedId)).isEqualTo(98L)
        assertThat(stockFixture.현재고(semiId)).isZero()
        assertThat(stockFixture.예약된_수(semiId)).isZero()
        assertThat(productionResultFacade.findShortageQty(productionFixture.생산오더("F-LH"))).isEqualTo(2L)

        // when: 12-04 금. 납기일이다
        val result = shipmentFacade.shipDue(at(12, 4, 10, 0))

        // then: 나눠 보내지 않으므로 아무것도 나가지 않고 모자란 2개만 알린다. 수주 줄은 계획된 채로 남는다
        assertThat(result.shipped).isEmpty()
        assertThat(result.short).containsExactly(ShortLineDto(orderNo, 1, 2))
        assertThat(result.failed).isEmpty()
        assertThat(shipmentFixture.출하들()).isEmpty()
        assertThat(stockFixture.이동들()).extracting("itemCode", "movementType", "qty").containsExactly(
            tuple("S-LH", "PRODUCTION", 98L),
            tuple("F-LH", "PRODUCTION", 98L),
            tuple("S-LH", "CONSUMPTION", -98L),
        )
        assertThat(stockFixture.예약들()).extracting("itemCode", "qty", "status")
            .containsExactlyInAnyOrder(tuple("S-LH", 98L, "CONSUMED"), tuple("F-LH", 98L, "ACTIVE"))
        assertThat(stockFixture.현재고(finishedId)).isEqualTo(98L)
        assertThat(lineStatus(orderNo)).isEqualTo("PLANNED")
    }

    // A사의 F-LH 100개(납기 12-04)를 API 로 주문하고 수주번호를 돌려준다
    private fun order(): String {
        val registered = mvc.post().uri("/api/erp/sales-orders").contentType(MediaType.APPLICATION_JSON).content(
            """
            {
              "customerId": $customerId,
              "lines": [{"itemCode": "F-LH", "orderQty": 100, "dueDate": "2026-12-04"}]
            }
            """,
        ).exchange()
        assertThat(registered).hasStatus(HttpStatus.CREATED)
        return registered.string("$.orderNo")
    }

    // 11-24 의 사출. 06:00 부터 45초마다 52번 찍고(104개) 07:45 에 매분 도는 계산이 돈다
    private fun mold(defectQty: Long) {
        val molding = productionFixture.작업지시("S-LH", LocalDate.of(2026, 11, 24))
        productionFixture.사이클(molding, count = 52, from = at(11, 24, 6, 0))
        productionFixture.불량(molding, qty = defectQty, detectedAt = at(11, 24, 7, 0))
        assertThat(productionResultFacade.recalculateActive(at(11, 24, 7, 45)).failed).isEmpty()
    }

    // 11-25 의 조립. 06:00 부터 30초마다 하나씩 조립하고 recalculateAt 에 매분 도는 계산이 돈다
    private fun assemble(
        qty: Long,
        recalculateAt: LocalDateTime,
    ) {
        val assembly = productionFixture.작업지시("F-LH", LocalDate.of(2026, 11, 25))
        productionFixture.사이클(assembly, count = qty, from = at(11, 25, 6, 0), everySec = 30)
        assertThat(productionResultFacade.recalculateActive(recalculateAt).failed).isEmpty()
    }

    private fun productionOrderStatus(itemCode: String): String =
        planningFixture.생산오더들().single { it.itemCode == itemCode }.status

    // 수주 줄의 상태는 사람이 보는 API 로 읽는다
    private fun lineStatus(orderNo: String): String {
        val found = mvc.get().uri("/api/erp/sales-orders/{orderNo}", orderNo).exchange()
        assertThat(found).hasStatusOk()
        return found.string("$.lines[0].status")
    }

    private fun MvcTestResult.string(path: String): String =
        read<Any>(response.contentAsString, path).toString()

    companion object {
        private fun at(
            month: Int,
            dayOfMonth: Int,
            hour: Int,
            minute: Int,
        ): LocalDateTime = LocalDateTime.of(2026, month, dayOfMonth, hour, minute)
    }
}
