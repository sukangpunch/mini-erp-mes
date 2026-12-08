package com.minierp.core.flow.facade

import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.flow.dto.internal.PlanningResultDto
import com.minierp.core.erp.planning.exception.PlanningErrorCode.ALREADY_RUNNING
import com.minierp.core.erp.planning.fixture.PlanningFixture
import com.minierp.core.mes.workorder.fixture.WorkOrderFixture
import com.minierp.core.erp.planning.service.PlanningLockService
import com.minierp.core.erp.salesorder.domain.OrderLineStatus
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.mapper.SalesOrderMapper
import com.minierp.core.erp.salesorder.service.SalesOrderService
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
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
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * 계획이 한 번에 하나만 도는지를 실제 Oracle 에서 본다. 계획마다 따로 커밋하므로 롤백으로 감싸지 않고 끝난 뒤에 지운다.
 *
 * "실행 중"인 상태는 테스트가 열쇠를 직접 쥐어서 만든다. 그래야 언제나 같은 순서로 확인할 수 있다.
 * 여러 곳에서 동시에 실행하는 테스트는 어떻게 맞물릴지 정할 수 없고, "어떻게 맞물려도 결과가 같다"를 본다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest
class PlanningFacadeConcurrencyTest {

    @Autowired
    lateinit var planningFacade: PlanningFacade

    @Autowired
    lateinit var planningLockService: PlanningLockService

    @Autowired
    lateinit var salesOrderService: SalesOrderService

    @Autowired
    lateinit var salesOrderMapper: SalesOrderMapper

    @Autowired
    lateinit var transactionTemplate: TransactionTemplate

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var planningFixture: PlanningFixture

    @Autowired
    lateinit var workOrderFixture: WorkOrderFixture

    private lateinit var orderNo: String

    @BeforeEach
    fun `작은 공장과 만들어야 하는 수주 줄 하나를 넣는다`() {
        val finishedId = masterFixture.완제품("F-LH")
        val semiId = masterFixture.반제품("S-LH")
        masterFixture.자재명세(finishedId, semiId)
        masterFixture.금형을_올릴_수_있다(masterFixture.금형("M-01", semiId), masterFixture.사출기("eq03"), cycleTimeSec = "45")
        masterFixture.금형을_올릴_수_있다(masterFixture.받침대("J-01", finishedId), masterFixture.조립기("as01"), cycleTimeSec = "30")
        masterFixture.근무_달력(FixedClockConfiguration.NOW.toLocalDate(), LocalDate.of(2026, 12, 4))

        val line = NewSalesOrderLineDto(finishedId, "F-LH", 100, LocalDate.of(2026, 11, 27))
        orderNo = salesOrderService.register(NewSalesOrderDto(masterFixture.고객("A사"), null, ORDERED_AT, listOf(line))).orderNo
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
            fun `앞의 계획이 끝나면 다시 실행할 수 있다`() {
                // given: 다른 계획이 열쇠를 쥐었다가 끝났다
                transactionTemplate.execute { planningLockService.acquire() }

                // when
                val result = planningFacade.plan()

                // then
                assertThat(result.planned).extracting("orderNo").containsExactly(orderNo)
                assertThat(statusOf()).isEqualTo(OrderLineStatus.PLANNED)
            }

            @Test
            fun `여러 곳에서 동시에 실행해도 수주 줄은 한 번만 계획된다`() {
                // given
                val start = CountDownLatch(1)
                val pool = Executors.newFixedThreadPool(RUNNERS)

                // when: 네 곳에서 같은 순간에 계획한다. 밀려난 것은 "이미 실행 중"으로 끝난다
                val results = try {
                    (1..RUNNERS)
                        .map {
                            pool.submit<PlanningResultDto?> {
                                start.await()
                                try {
                                    planningFacade.plan()
                                } catch (e: BusinessException) {
                                    if (e.errorCode != ALREADY_RUNNING) throw e
                                    null
                                }
                            }
                        }
                        .also { start.countDown() }
                        .map { it.get(60, TimeUnit.SECONDS) }
                } finally {
                    // 하나가 실패해도 나머지가 모두 멈춘 뒤에 지우게 한다
                    pool.shutdownNow()
                    pool.awaitTermination(60, TimeUnit.SECONDS)
                }

                // then: 누가 돌았든 수주 줄을 계획한 것은 하나뿐이고, 생산오더와 작업지시가 두 번 생기지 않는다
                assertThat(results.filterNotNull().sumOf { it.planned.size }).isEqualTo(1)
                assertThat(statusOf()).isEqualTo(OrderLineStatus.PLANNED)
                assertThat(planningFixture.생산오더들()).hasSize(2)
                assertThat(workOrderFixture.작업지시들()).hasSize(2)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `계획이 실행 중일 때 또 실행하면 뒤의 것은 기다리지 않고 물러나고 아무것도 만들지 않는다`() {
                // given & when: 다른 계획이 열쇠를 쥐고 있는 동안 계획을 실행한다
                transactionTemplate.execute {
                    planningLockService.acquire()

                    // then: 풀릴 때까지 기다리지 않는다. 기다렸다면 여기서 시간 초과로 끝난다
                    assertThatThrownBy { planInAnotherThread() }
                        .isInstanceOf(ExecutionException::class.java)
                        .cause()
                        .isInstanceOf(BusinessException::class.java)
                        .extracting("errorCode")
                        .isEqualTo(ALREADY_RUNNING)
                }
                assertThat(statusOf()).isEqualTo(OrderLineStatus.OPEN)
                assertThat(planningFixture.생산오더들()).isEmpty()
                assertThat(workOrderFixture.작업지시들()).isEmpty()
            }
        }
    }

    // 트랜잭션은 스레드에 묶여 있다. 다른 스레드에서 불러야 다른 계획이 된다
    private fun planInAnotherThread(): PlanningResultDto {
        val other = Executors.newSingleThreadExecutor()
        try {
            return other.submit<PlanningResultDto> { planningFacade.plan() }.get(30, TimeUnit.SECONDS)
        } finally {
            other.shutdownNow()
        }
    }

    private fun statusOf(): OrderLineStatus = salesOrderMapper.findLinesByOrderNo(orderNo).single().status

    companion object {
        private const val RUNNERS = 4
        private val ORDERED_AT: LocalDateTime = LocalDateTime.of(2026, 11, 20, 9, 0)
    }
}
