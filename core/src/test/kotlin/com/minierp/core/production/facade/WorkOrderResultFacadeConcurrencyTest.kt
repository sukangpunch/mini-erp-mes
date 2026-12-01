package com.minierp.core.production.facade

import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.planning.facade.PlanningFacade
import com.minierp.core.planning.fixture.PlanningFixture
import com.minierp.core.production.fixture.ProductionFixture
import com.minierp.core.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.salesorder.service.SalesOrderService
import org.assertj.core.api.Assertions.assertThat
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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * 같은 작업지시를 여러 곳에서 동시에 다시 계산하는 경우를 실제 Oracle 에서 본다.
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
                val finishedId = masterFixture.완제품("F-LH")
                val semiId = masterFixture.반제품("S-LH")
                masterFixture.자재명세(finishedId, semiId)
                masterFixture.금형을_올릴_수_있다(masterFixture.금형("M-01", semiId), masterFixture.사출기("eq03"), cycleTimeSec = "45")
                masterFixture.금형을_올릴_수_있다(masterFixture.받침대("J-01", finishedId), masterFixture.조립기("as01"), cycleTimeSec = "30")
                masterFixture.근무_달력(FixedClockConfiguration.NOW.toLocalDate(), LocalDate.of(2026, 12, 4))
                masterFixture.교대()
                masterFixture.불량_유형("SILVER_STREAK", "은줄")
                val line = NewSalesOrderLineDto(finishedId, "F-LH", 100, LocalDate.of(2026, 11, 27))
                salesOrderService.register(NewSalesOrderDto(masterFixture.고객("A사"), null, LocalDateTime.of(2026, 11, 20, 9, 0), listOf(line)))
                planningFacade.plan()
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
        }
    }

    companion object {
        private const val CALLERS = 8
    }
}
