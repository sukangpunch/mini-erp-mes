package com.minierp.core.flow.facade

import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.scheduling.exception.SchedulingErrorCode.NO_SLOT_IN_WORK_CALENDAR
import com.minierp.core.erp.planning.fixture.PlanningFixture
import com.minierp.core.mes.workorder.fixture.WorkOrderFixture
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
 * 수주 줄 하나가 한 묶음으로 커밋되거나 되돌아가는지를 실제 Oracle 에서 본다.
 * 롤백으로 감싸면 수주 줄마다의 트랜잭션이 테스트의 것에 묻히므로, 실제로 커밋하게 두고 끝난 뒤에 지운다.
 *
 * 여러 번 쓴 뒤에 실패하게 하려고 근무일을 화요일 하루만 남긴다. 예약 둘, 생산오더 둘, 사출 작업지시까지 쓴 뒤에
 * 조립할 근무일이 없어 실패한다. 계획하는 날은 멈춘 시계의 2026-11-23 월요일이다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest
class PlanningFacadeTransactionalTest {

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

    private var customerId: Long = 0
    private var finishedId: Long = 0
    private var semiId: Long = 0

    @BeforeEach
    fun `작은 공장을 넣고 근무일을 화요일 하루만 남긴다`() {
        customerId = masterFixture.고객("A사")
        finishedId = masterFixture.완제품("F-LH")
        semiId = masterFixture.반제품("S-LH")
        masterFixture.자재명세(finishedId, semiId)
        masterFixture.금형을_올릴_수_있다(masterFixture.금형("M-01", semiId), masterFixture.사출기("eq03"), cycleTimeSec = "45")
        masterFixture.금형을_올릴_수_있다(masterFixture.받침대("J-01", finishedId), masterFixture.조립기("as01"), cycleTimeSec = "30")

        masterFixture.근무_달력(NOV_23, LAST_DAY)
        generateSequence(TUESDAY.plusDays(1)) { it.plusDays(1) }.takeWhile { it <= LAST_DAY }.forEach { masterFixture.쉬는_날(it) }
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
            fun `뒤의 수주 줄이 되돌아가도 앞에서 계획한 수주 줄은 그대로 남는다`() {
                // given: 완제품 재고 30개. 앞의 수주 줄은 20개라 재고로 채워지고, 뒤의 수주 줄은 만들어야 하는데 조립할 날이 없다
                stockFixture.재고(finishedId, onHandQty = 30)
                val first = register(20, dueDate = TUESDAY.plusDays(2))
                val second = register(100, dueDate = TUESDAY.plusDays(3))

                // when
                val result = planningFacade.plan()

                // then: 뒤의 수주 줄이 잡았던 10개만 되돌아가고 앞의 20개는 남는다
                assertThat(statusOf(first)).isEqualTo(OrderLineStatus.PLANNED)
                assertThat(statusOf(second)).isEqualTo(OrderLineStatus.OPEN)
                assertThat(stockFixture.예약들()).extracting("orderNo", "qty").containsExactly(tuple(first, 20L))
                assertThat(stockFixture.쓸_수_있는_재고(finishedId)).isEqualTo(10)
                assertThat(result.planned).extracting("orderNo").containsExactly(first)
                assertThat(result.skipped).extracting("orderNo", "reason").containsExactly(tuple(second, NO_SLOT_IN_WORK_CALENDAR))
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `사출까지 잡은 뒤에 조립할 날이 없으면 그 수주 줄의 예약, 생산오더, 작업지시가 모두 되돌아간다`() {
                // given: 완제품 30개와 성형품 10개를 예약하고 화요일에 사출 62개를 잡은 뒤, 조립할 근무일이 없어 실패한다
                stockFixture.재고(finishedId, onHandQty = 30)
                stockFixture.재고(semiId, onHandQty = 10)
                val orderNo = register(100, dueDate = TUESDAY.plusDays(3))

                // when
                val result = planningFacade.plan()

                // then: 쓸 수 있는 재고가 계획하기 전과 같고 아무것도 남지 않는다
                assertThat(result.skipped).extracting("orderNo", "reason").containsExactly(tuple(orderNo, NO_SLOT_IN_WORK_CALENDAR))
                assertThat(statusOf(orderNo)).isEqualTo(OrderLineStatus.OPEN)
                assertThat(stockFixture.예약들()).isEmpty()
                assertThat(stockFixture.쓸_수_있는_재고(finishedId)).isEqualTo(30)
                assertThat(stockFixture.쓸_수_있는_재고(semiId)).isEqualTo(10)
                assertThat(planningFixture.생산오더들()).isEmpty()
                assertThat(workOrderFixture.작업지시들()).isEmpty()
            }
        }
    }

    private fun register(
        qty: Long,
        dueDate: LocalDate,
    ): String {
        val line = NewSalesOrderLineDto(finishedId, "F-LH", qty, dueDate)
        return salesOrderService.register(NewSalesOrderDto(customerId, null, ORDERED_AT, listOf(line))).orderNo
    }

    private fun statusOf(orderNo: String): OrderLineStatus = salesOrderMapper.findLinesByOrderNo(orderNo).single().status

    companion object {
        private val NOV_23: LocalDate = FixedClockConfiguration.NOW.toLocalDate()
        private val TUESDAY: LocalDate = LocalDate.of(2026, 11, 24)
        private val LAST_DAY: LocalDate = LocalDate.of(2026, 12, 4)
        private val ORDERED_AT: LocalDateTime = LocalDateTime.of(2026, 11, 20, 9, 0)
    }
}
