package com.minierp.core.mes.production.facade

import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.erp.planning.facade.PlanningFacade
import com.minierp.core.erp.planning.fixture.PlanningFixture
import com.minierp.core.erp.planning.mapper.ProductionOrderMapper
import com.minierp.core.mes.production.fixture.ProductionFixture
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.stock.fixture.StockFixture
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
import org.springframework.transaction.support.TransactionTemplate
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * 같은 작업지시나 같은 생산오더의 작업지시들을 여러 곳에서 동시에 다시 계산하는 경우를 실제 Oracle 에서 본다.
 * 배치가 도는 중에 수집기가 같은 작업지시를 다시 계산하게 하는 때가 그렇다. 따로 커밋하므로 롤백으로 감싸지 않고 끝난 뒤에 지운다.
 *
 * 여덟 곳이 어떤 순서로 맞물릴지는 정할 수 없다. 이 테스트가 보는 것은 "어떻게 맞물려도 결과가 같고 오류가 없다"이다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest
class WorkOrderResultFacadeConcurrencyTest {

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
    lateinit var productionFixture: ProductionFixture

    @Autowired
    lateinit var stockFixture: StockFixture

    @Autowired
    lateinit var productionOrderMapper: ProductionOrderMapper

    @Autowired
    lateinit var transactionTemplate: TransactionTemplate


    @AfterEach
    fun `넣은 것을 지운다`() {
        masterFixture.계획과_기준정보를_지운다()
    }

    @Nested
    @DisplayName("recalculate - 작업지시 하나의 실적을 다시 계산한다")
    inner class Recalculate {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `같은 작업지시를 동시에 다시 계산해도 실적은 한 줄이고 오류로 끝나는 것이 없다`() {
                // given: 실적이 아직 없는 사출 작업지시에 사이클 30개와 불량 2개가 있다
                planOrderOf(100)
                val molding = productionFixture.작업지시("S-LH", LocalDate.of(2026, 11, 24))
                productionFixture.사이클(molding, count = 30, from = LocalDateTime.of(2026, 11, 24, 7, 0))
                productionFixture.불량(molding, qty = 2, detectedAt = LocalDateTime.of(2026, 11, 24, 7, 10))
                val start = CountDownLatch(1)
                val pool = Executors.newFixedThreadPool(CALLERS)

                // when: 여덟 곳에서 같은 순간에 다시 계산한다
                try {
                    (1..CALLERS)
                        .map {
                            pool.submit {
                                start.await()
                                workOrderResultFacade.recalculate(molding.workOrderId, now = LocalDateTime.of(2026, 11, 24, 7, 30))
                            }
                        }
                        .also { start.countDown() }
                        .forEach { it.get(60, TimeUnit.SECONDS) }
                } finally {
                    // 하나가 실패해도 나머지가 모두 멈춘 뒤에 지우게 한다
                    pool.shutdownNow()
                    pool.awaitTermination(60, TimeUnit.SECONDS)
                }

                // then: 처음 넣는 줄을 둘이 함께 넣으려다 부딪히지 않는다
                assertThat(productionFixture.실적들())
                    .extracting("shiftName", "cycleCount", "producedQty", "defectQty", "goodQty")
                    .containsExactly(tuple("주간", 30L, 60L, 2L, 58L))
                assertThat(planningFixture.작업지시들()).filteredOn { it.itemCode == "S-LH" }.extracting("status").containsExactly("RUNNING")
            }

            @Test
            fun `다른 쪽이 그 생산오더를 잡고 있으면 풀릴 때까지 기다렸다가 마감한다`() {
                // given: 도는 중인 사출 작업지시가 다 찍었고 양품은 98개다. 같은 생산오더의 다른 작업지시가 마감하며
                // 그 생산오더를 잡고 있는 것처럼 테스트가 잠근다. 생산오더의 상태를 바꾸는 문장도 그 줄을 기다리므로,
                // 미리 한 번 돌려 진행 중으로 두고 양품을 모자라게 해 끝남으로 바꾸지 않게 한다. 그러면 잠금만이 기다리게 한다
                planOrderOf(100)
                val molding = productionFixture.작업지시("S-LH", LocalDate.of(2026, 11, 24))
                productionFixture.사이클(molding, count = 30, from = LocalDateTime.of(2026, 11, 24, 7, 0))
                workOrderResultFacade.recalculate(molding.workOrderId, now = LocalDateTime.of(2026, 11, 24, 7, 30))
                productionFixture.사이클(molding, count = 22, from = LocalDateTime.of(2026, 11, 24, 7, 30))
                productionFixture.불량(molding, qty = 6, detectedAt = LocalDateTime.of(2026, 11, 24, 7, 35))
                val productionOrderId = productionFixture.생산오더("S-LH")
                val locked = CountDownLatch(1)
                val release = CountDownLatch(1)
                val pool = Executors.newFixedThreadPool(2)

                try {
                    val holder = pool.submit {
                        transactionTemplate.executeWithoutResult {
                            productionOrderMapper.findByIdForUpdate(productionOrderId)
                            locked.countDown()
                            release.await()
                        }
                    }
                    locked.await(10, TimeUnit.SECONDS)

                    // when
                    val recalculation = pool.submit { workOrderResultFacade.recalculate(molding.workOrderId, now = LocalDateTime.of(2026, 11, 24, 7, 40)) }

                    // then: 잠금이 풀리기 전에는 예약을 잡지 못한다. 기다리지 않으면 이미 잡힌 예약을 커밋 전의 것으로 읽는다
                    assertThatThrownBy { recalculation.get(2, TimeUnit.SECONDS) }.isInstanceOf(TimeoutException::class.java)
                    release.countDown()
                    holder.get(60, TimeUnit.SECONDS)
                    recalculation.get(60, TimeUnit.SECONDS)
                } finally {
                    release.countDown()
                    pool.shutdownNow()
                    pool.awaitTermination(60, TimeUnit.SECONDS)
                }
                assertThat(stockFixture.예약들()).extracting("itemCode", "qty").containsExactly(tuple("S-LH", 98L))
            }
        }
    }

    // 작은 공장에 A사의 F-LH 주문 하나를 받아 계획까지 실행한다
    private fun planOrderOf(qty: Long) {
        val finishedId = masterFixture.완제품("F-LH")
        val semiId = masterFixture.반제품("S-LH")
        masterFixture.자재명세(finishedId, semiId)
        masterFixture.금형을_올릴_수_있다(masterFixture.금형("M-01", semiId), masterFixture.사출기("eq03"), cycleTimeSec = "45")
        masterFixture.금형을_올릴_수_있다(masterFixture.받침대("J-01", finishedId), masterFixture.조립기("as01"), cycleTimeSec = "30")
        masterFixture.근무_달력(FixedClockConfiguration.NOW.toLocalDate(), LocalDate.of(2026, 12, 18))
        masterFixture.교대()
        masterFixture.불량_유형("SILVER_STREAK", "은줄")
        val line = NewSalesOrderLineDto(finishedId, "F-LH", qty, LocalDate.of(2026, 12, 4))
        salesOrderService.register(NewSalesOrderDto(masterFixture.고객("A사"), null, LocalDateTime.of(2026, 11, 20, 9, 0), listOf(line)))
        planningFacade.plan()
    }

    companion object {
        private const val CALLERS = 8
    }
}
