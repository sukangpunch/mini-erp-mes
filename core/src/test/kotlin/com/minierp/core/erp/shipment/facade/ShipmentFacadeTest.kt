package com.minierp.core.erp.shipment.facade

import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.erp.planning.facade.PlanningFacade
import com.minierp.core.erp.planning.fixture.PlanningFixture
import com.minierp.core.mes.production.facade.ProductionResultFacade
import com.minierp.core.mes.production.fixture.ProductionFixture
import com.minierp.core.mes.production.fixture.WorkOrderRef
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.shipment.dto.internal.FailedLineDto
import com.minierp.core.erp.shipment.dto.internal.ShortLineDto
import com.minierp.core.erp.shipment.fixture.ShipmentFixture
import com.minierp.core.erp.stock.exception.StockErrorCode.CORRECTION_EXCEEDS_STOCK
import com.minierp.core.erp.stock.exception.StockErrorCode.SHIPMENT_EXCEEDS_STOCK
import com.minierp.core.erp.stock.fixture.StockFixture
import com.minierp.core.erp.stock.service.StockService
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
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
 * 출하의 입구를 실제 Oracle 에서 끝까지 돌린다. API 가 없는 기능이라 이 클래스가 컨트롤러의 자리를 대신한다.
 * 시나리오(docs/domain/scenarios/assembly-shipment.md)의 SHIP-01 ~ SHIP-03 을 옮긴 것이다.
 *
 * 주문은 A사의 F-LH 100개, 납기 12-04 금요일이다. 계획하는 날은 멈춘 시계의 11-23 월요일이다.
 * 완제품 재고가 계획 전에 있으면 계획이 그것을 예약해 생산 없이 보낼 수 있다. 수주 줄마다 따로 커밋하므로 롤백으로 감싸지 않고 끝난 뒤에 지운다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest
class ShipmentFacadeTest {

    @Autowired
    lateinit var shipmentFacade: ShipmentFacade

    @Autowired
    lateinit var planningFacade: PlanningFacade

    @Autowired
    lateinit var productionResultFacade: ProductionResultFacade

    @Autowired
    lateinit var salesOrderService: SalesOrderService

    @Autowired
    lateinit var stockService: StockService

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var planningFixture: PlanningFixture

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

    @Nested
    @DisplayName("shipDue - 납기일이 된 수주 줄을 보낸다")
    inner class ShipDue {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `납기일에 예약된 완제품을 다 보낸다`() {
                // given: 계획이 창고의 완제품 100개를 A사 몫으로 예약했다
                stockFixture.재고(finishedId, onHandQty = 100)
                val orderNo = planOrderOf(100)

                // when: 납기일 금요일 10시
                val result = shipmentFacade.shipDue(at(12, 4, 10, 0))

                // then: SHIP-01-1, SHIP-03. 출하가 하나 생기고 재고와 예약이 줄고 수주 줄이 납품 완료가 된다
                assertThat(result.shipped).extracting("orderNo", "lineNo", "qty").containsExactly(tuple(orderNo, 1L, 100L))
                assertThat(shipmentFixture.출하들()).extracting("orderNo", "qty").containsExactly(tuple(orderNo, 100L))
                assertThat(shipmentFixture.출하들().single().shipmentNo).isEqualTo(result.shipped.single().shipmentNo).startsWith("SH-20261204-")
                assertThat(stockFixture.이동들()).extracting("itemCode", "movementType", "qty").containsExactly(tuple("F-LH", "SHIPMENT", -100L))
                assertThat(stockFixture.현재고(finishedId)).isZero()
                assertThat(stockFixture.예약된_수(finishedId)).isZero()
                assertThat(stockFixture.예약들()).extracting("itemCode", "qty", "status").containsExactly(tuple("F-LH", 100L, "CONSUMED"))
                assertThat(shipmentFixture.수주_줄의_상태(orderNo)).isEqualTo("SHIPPED")
            }

            @Test
            fun `납기일 전에는 보내지 않는다`() {
                // given
                stockFixture.재고(finishedId, onHandQty = 100)
                val orderNo = planOrderOf(100)

                // when: 목요일이다
                val result = shipmentFacade.shipDue(at(12, 3, 10, 0))

                // then: SHIP-01-2
                assertThat(result.shipped).isEmpty()
                assertThat(shipmentFixture.출하들()).isEmpty()
                assertThat(stockFixture.현재고(finishedId)).isEqualTo(100L)
                assertThat(shipmentFixture.수주_줄의_상태(orderNo)).isEqualTo("PLANNED")
            }

            @Test
            fun `모자라면 보내지 않고 모자란 수량을 알린다`() {
                // given: 창고의 완제품이 98개라 계획이 98개를 예약하고 2개를 만들기로 했다. 아직 만들지 않았다
                stockFixture.재고(finishedId, onHandQty = 98)
                val orderNo = planOrderOf(100)

                // when
                val result = shipmentFacade.shipDue(at(12, 4, 10, 0))

                // then: SHIP-02-1. 나눠 보내지 않는다
                assertThat(result.shipped).isEmpty()
                assertThat(result.short).containsExactly(ShortLineDto(orderNo, 1, 2))
                assertThat(shipmentFixture.출하들()).isEmpty()
                assertThat(stockFixture.현재고(finishedId)).isEqualTo(98L)
                assertThat(shipmentFixture.수주_줄의_상태(orderNo)).isEqualTo("PLANNED")
            }

            @Test
            fun `납기일이 지나 다 채워지면 그때 보낸다`() {
                // given: 금요일에 2개가 모자라 못 보냈다. 그 뒤에 조립이 2개를 만들어 A사 몫으로 들어왔다
                stockFixture.재고(finishedId, onHandQty = 98)
                val orderNo = planOrderOf(100)
                shipmentFacade.shipDue(at(12, 4, 10, 0))
                val lineId = stockFixture.수주_줄의_번호(orderNo)
                stockService.receiveProduction(finishedId, 2, assembly().workOrderId, at(12, 5, 9, 0))
                stockService.matchProductionReservation(lineId, finishedId, 2, at(12, 5, 9, 0))

                // when: 다음 주 월요일
                val result = shipmentFacade.shipDue(at(12, 7, 10, 0))

                // then: SHIP-02-2. 납기를 넘겨 100개를 보낸다
                assertThat(result.shipped).extracting("qty").containsExactly(100L)
                assertThat(stockFixture.현재고(finishedId)).isZero()
                assertThat(stockFixture.예약들()).extracting("qty", "source", "status")
                    .containsExactly(tuple(98L, "FROM_STOCK", "CONSUMED"), tuple(2L, "FROM_PRODUCTION", "CONSUMED"))
                assertThat(shipmentFixture.수주_줄의_상태(orderNo)).isEqualTo("SHIPPED")
            }

            @Test
            fun `이미 보낸 수주 줄은 다시 보내지 않는다`() {
                // given: 금요일에 보냈다
                stockFixture.재고(finishedId, onHandQty = 100)
                planOrderOf(100)
                shipmentFacade.shipDue(at(12, 4, 10, 0))

                // when: 한 번 더 돈다
                val result = shipmentFacade.shipDue(at(12, 4, 11, 0))

                // then
                assertThat(result.shipped).isEmpty()
                assertThat(shipmentFixture.출하들()).hasSize(1)
            }

            @Test
            fun `새벽은 전날 작업일이라 그날이 납기인 줄은 아직 보내지 않는다`() {
                // given
                stockFixture.재고(finishedId, onHandQty = 100)
                planOrderOf(100)

                // when: 금요일 새벽 3시는 목요일 작업일이다
                val result = shipmentFacade.shipDue(at(12, 4, 3, 0))

                // then
                assertThat(result.shipped).isEmpty()
            }

            @Test
            fun `보낸 뒤에 완제품의 불량이 늦게 오면 그 정정만 되돌리고 알린다`() {
                // given: 사출과 조립을 거쳐 만든 완제품 100개를 보냈다. 그 뒤에 조립 불량 1개가 늦게 기록됐다
                val orderNo = planOrderOf(100)
                val molding = productionFixture.작업지시("S-LH", LocalDate.of(2026, 11, 24))
                productionFixture.사이클(molding, count = 52, from = at(11, 24, 7, 0))
                productionResultFacade.recalculate(molding.workOrderId, now = at(11, 24, 7, 40))
                val assembly = assembly()
                productionFixture.사이클(assembly, count = 100, from = at(11, 25, 7, 0), everySec = 30)
                productionResultFacade.recalculate(assembly.workOrderId, now = at(11, 25, 7, 55))
                shipmentFacade.shipDue(at(12, 4, 10, 0))
                productionFixture.불량(assembly, qty = 1, detectedAt = at(11, 25, 8, 0))

                // when & then: 이미 보낸 것은 줄일 수 없다(ASM-05 와 같은 장치)
                assertThatThrownBy { productionResultFacade.recalculate(assembly.workOrderId, now = at(12, 4, 11, 0)) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(CORRECTION_EXCEEDS_STOCK)

                // then: 출하와 완제품 재고는 그대로다
                assertThat(shipmentFixture.출하들()).extracting("qty").containsExactly(100L)
                assertThat(stockFixture.현재고(finishedId)).isZero()
                assertThat(shipmentFixture.수주_줄의_상태(orderNo)).isEqualTo("SHIPPED")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `예약은 있는데 창고에 완제품이 없으면 그 줄만 보내지 않고 알린다`() {
                // given: 계획이 100개를 예약했는데 창고에서 10개가 사라졌다
                stockFixture.재고(finishedId, onHandQty = 100)
                val orderNo = planOrderOf(100)
                stockFixture.창고에서_사라졌다(finishedId, qty = 10)

                // when
                val result = shipmentFacade.shipDue(at(12, 4, 10, 0))

                // then: 출하도 재고의 변화도 남지 않는다
                assertThat(result.failed).containsExactly(FailedLineDto(orderNo, 1, SHIPMENT_EXCEEDS_STOCK))
                assertThat(shipmentFixture.출하들()).isEmpty()
                assertThat(stockFixture.이동들()).isEmpty()
                assertThat(stockFixture.현재고(finishedId)).isEqualTo(90L)
                assertThat(stockFixture.예약들()).extracting("status").containsExactly("ACTIVE")
                assertThat(shipmentFixture.수주_줄의_상태(orderNo)).isEqualTo("PLANNED")
            }
        }
    }

    // 계획이 만든 조립 작업지시
    private fun assembly(): WorkOrderRef =
        productionFixture.작업지시("F-LH", planningFixture.작업지시들().first { it.itemCode == "F-LH" }.workDate)

    // A사의 F-LH 주문 하나(납기 12-04)를 받아 계획까지 실행하고 수주번호를 돌려준다
    private fun planOrderOf(qty: Long): String {
        val line = NewSalesOrderLineDto(finishedId, "F-LH", qty, LocalDate.of(2026, 12, 4))
        val orderNo = salesOrderService.register(NewSalesOrderDto(customerId, null, LocalDateTime.of(2026, 11, 20, 9, 0), listOf(line))).orderNo
        planningFacade.plan()
        return orderNo
    }

    companion object {
        private fun at(
            month: Int,
            dayOfMonth: Int,
            hour: Int,
            minute: Int,
        ): LocalDateTime = LocalDateTime.of(2026, month, dayOfMonth, hour, minute)
    }
}
