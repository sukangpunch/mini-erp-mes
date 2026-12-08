package com.minierp.core.mes.production.facade

import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.flow.facade.PlanningFacade
import com.minierp.core.erp.planning.fixture.PlanningFixture
import com.minierp.core.mes.workorder.fixture.WorkOrderFixture
import com.minierp.core.mes.production.fixture.ProductionFixture
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.stock.exception.StockErrorCode.CORRECTION_EXCEEDS_STOCK
import com.minierp.core.erp.stock.fixture.StockFixture
import com.minierp.core.erp.stock.service.StockService
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.tuple
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 작업지시 하나의 다시 계산이 한 묶음으로 커밋되거나 되돌아가는지를 실제 Oracle 에서 본다.
 * 롤백으로 감싸면 그 묶음이 테스트의 트랜잭션에 묻히므로, 실제로 커밋하게 두고 끝난 뒤에 지운다.
 *
 * 여러 번 쓴 뒤에 실패하게 하려고 재고의 숫자가 이미 어긋난 품목을 준비한다(창고에 0 개인데 100 개가 예약됨).
 * 실적을 적고, 마감하고, 생산 입고와 재고 증가까지 쓴 뒤에 방금 넣은 양품을 예약하지 못해 실패한다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest
class WorkOrderResultFacadeTransactionalTest {

    @Autowired
    lateinit var workOrderResultFacade: WorkOrderResultFacade

    @Autowired
    lateinit var planningFacade: PlanningFacade

    @Autowired
    lateinit var salesOrderService: SalesOrderService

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
    lateinit var stockService: StockService

    private var orderNo: String = ""

    @AfterEach
    fun `넣은 것을 지운다`() {
        masterFixture.계획과_기준정보를_지운다()
    }

    @Nested
    @DisplayName("recalculate - 작업지시 하나의 실적을 다시 계산한다")
    inner class Recalculate {

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `예약에서 실패하면 실적과 마감과 상태와 재고가 모두 되돌아간다`() {
                // given: 사출 작업지시가 다 찍었다. 예약의 숫자가 어긋나 있다: 이 수주 줄 몫으로 생산해서 잡은 성형품 예약이
                // 필요 수량(100)보다 많은 150개이고 이미 다 소비돼, 마감하며 예약을 100개로 맞추려 해도 줄일 것이 없다
                val semiId = planOrderOf(100)
                val lineId = stockFixture.수주_줄의_번호(orderNo)
                stockFixture.재고(semiId, onHandQty = 150)
                stockService.matchProductionReservation(lineId, semiId, 150, LocalDateTime.of(2026, 11, 23, 9, 0))
                stockFixture.조립에_썼다(semiId, qty = 150)
                val molding = productionFixture.작업지시("S-LH", LocalDate.of(2026, 11, 24))
                productionFixture.사이클(molding, count = 52, from = LocalDateTime.of(2026, 11, 24, 7, 0))
                productionFixture.불량(molding, qty = 2, detectedAt = LocalDateTime.of(2026, 11, 24, 7, 10))

                // when & then: 실적을 마감하고 재고에 넣은 뒤, 마지막의 예약 맞추기에서 실패한다
                assertThatThrownBy { workOrderResultFacade.recalculate(molding.workOrderId, now = LocalDateTime.of(2026, 11, 24, 7, 40)) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(CORRECTION_EXCEEDS_STOCK)

                // then: 앞에서 쓴 것이 하나도 남지 않는다
                assertThat(productionFixture.실적들()).isEmpty()
                assertThat(workOrderFixture.작업지시들()).extracting("itemCode", "status").first().isEqualTo(tuple("S-LH", "RELEASED"))
                assertThat(planningFixture.생산오더들()).extracting("itemCode", "status").last().isEqualTo(tuple("S-LH", "PLANNED"))
                assertThat(stockFixture.이동들()).isEmpty()
                assertThat(stockFixture.현재고(semiId)).isEqualTo(0L)
                assertThat(stockFixture.예약들()).filteredOn { it.source == "FROM_PRODUCTION" }.extracting("qty", "status")
                    .containsExactly(tuple(150L, "CONSUMED"))
            }
        }
    }

    // 작은 공장에 A사의 F-LH 주문 하나를 받아 계획까지 실행하고 성형품의 품목 번호를 돌려준다
    private fun planOrderOf(qty: Long): Long {
        val finishedId = masterFixture.완제품("F-LH")
        val semiId = masterFixture.반제품("S-LH")
        masterFixture.자재명세(finishedId, semiId)
        masterFixture.금형을_올릴_수_있다(masterFixture.금형("M-01", semiId), masterFixture.사출기("eq03"), cycleTimeSec = "45")
        masterFixture.금형을_올릴_수_있다(masterFixture.받침대("J-01", finishedId), masterFixture.조립기("as01"), cycleTimeSec = "30")
        masterFixture.근무_달력(FixedClockConfiguration.NOW.toLocalDate(), LocalDate.of(2026, 12, 18))
        masterFixture.교대()
        masterFixture.불량_유형("SILVER_STREAK", "은줄")
        val line = NewSalesOrderLineDto(finishedId, "F-LH", qty, LocalDate.of(2026, 12, 4))
        orderNo = salesOrderService.register(NewSalesOrderDto(masterFixture.고객("A사"), null, LocalDateTime.of(2026, 11, 20, 9, 0), listOf(line))).orderNo
        planningFacade.plan()
        return semiId
    }
}
