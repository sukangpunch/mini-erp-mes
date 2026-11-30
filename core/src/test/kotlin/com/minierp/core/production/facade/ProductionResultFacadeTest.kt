package com.minierp.core.production.facade

import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.planning.facade.PlanningFacade
import com.minierp.core.planning.fixture.PlanningFixture
import com.minierp.core.production.fixture.ProductionFixture
import com.minierp.core.production.fixture.WorkOrderRef
import com.minierp.core.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.salesorder.service.SalesOrderService
import com.minierp.core.workorder.exception.WorkOrderErrorCode.WORK_ORDER_NOT_FOUND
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
 * 실적을 다시 계산하는 입구를 실제 Oracle 에서 끝까지 돌린다. API 가 없는 기능이라 이 클래스가 컨트롤러의 자리를 대신한다.
 * 시나리오(docs/domain/scenarios/production-result.md)의 RES-01 ~ RES-03 을 옮긴 것이다.
 *
 * 설비가 없는 단계라 사이클 기록과 불량 기록은 테스트가 직접 넣는다. 작업지시는 계획을 실제로 실행해 만든다.
 * 계획하는 날은 멈춘 시계의 2026-11-23 월요일이고, 사출은 11-24 화요일, 조립은 그 뒤의 근무일이다.
 * 작업지시마다 따로 커밋하므로 롤백으로 감싸지 않고 끝난 뒤에 지운다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest
class ProductionResultFacadeTest {

    @Autowired
    lateinit var productionResultFacade: ProductionResultFacade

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

    private var customerId: Long = 0
    private var finishedId: Long = 0

    @BeforeEach
    fun `작은 공장과 교대, 불량 유형을 넣는다`() {
        customerId = masterFixture.고객("A사")
        finishedId = masterFixture.완제품("F-LH")
        val semiId = masterFixture.반제품("S-LH")
        masterFixture.자재명세(finishedId, semiId)
        masterFixture.금형을_올릴_수_있다(masterFixture.금형("M-01", semiId), masterFixture.사출기("eq03"), cycleTimeSec = "45")
        masterFixture.금형을_올릴_수_있다(masterFixture.받침대("J-01", finishedId), masterFixture.조립기("as01"), cycleTimeSec = "30")
        masterFixture.근무_달력(FixedClockConfiguration.NOW.toLocalDate(), LocalDate.of(2026, 12, 18))
        masterFixture.교대()
        masterFixture.불량_유형("SILVER_STREAK", "은줄")
        masterFixture.불량_유형("SHORT_SHOT", "미성형")
    }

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
            fun `사이클 수와 불량 기록에서 만든 수량과 양품이 나온다`() {
                // given: 사출 작업지시(104개)에 사이클 30개가 찍혔고 불량 기록은 은줄 2개다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 30, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 2, detectedAt = at(24, 7, 10))

                // when
                productionResultFacade.recalculate(molding.workOrderId)

                // then: 만든 수량은 30 × 2칸이다. 아직 마감되지 않았다
                assertThat(productionFixture.실적들())
                    .extracting("itemCode", "workDate", "shiftName", "cycleCount", "producedQty", "defectQty", "goodQty", "status")
                    .containsExactly(tuple("S-LH", day(24), "주간", 30L, 60L, 2L, 58L, "OPEN"))
            }

            @Test
            fun `다시 계산해도 같다`() {
                // given
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 30, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 2, detectedAt = at(24, 7, 10))

                // when: 세 번 다시 계산한다
                repeat(3) { productionResultFacade.recalculate(molding.workOrderId) }

                // then: 받을 때마다 더하지 않으므로 숫자가 불어나지 않는다
                assertThat(productionFixture.실적들())
                    .extracting("cycleCount", "producedQty", "defectQty", "goodQty")
                    .containsExactly(tuple(30L, 60L, 2L, 58L))
            }

            @Test
            fun `기록이 늘면 다음 계산에 반영된다`() {
                // given: 한 번 계산한 뒤에 사이클 10개와 미성형 1개가 더 들어왔다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 30, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 2, detectedAt = at(24, 7, 10))
                productionResultFacade.recalculate(molding.workOrderId)
                productionFixture.사이클(molding, count = 10, from = at(24, 7, 22, 30))
                productionFixture.불량(molding, qty = 1, detectedAt = at(24, 7, 28), defectTypeCode = "SHORT_SHOT")

                // when
                productionResultFacade.recalculate(molding.workOrderId)

                // then: 불량은 유형을 가리지 않고 더한다
                assertThat(productionFixture.실적들())
                    .extracting("cycleCount", "producedQty", "defectQty", "goodQty")
                    .containsExactly(tuple(40L, 80L, 3L, 77L))
            }

            @Test
            fun `조립은 한 번에 하나다`() {
                // given: 조립 작업지시(100개)에 사이클 40개가 찍혔다
                val assembly = planOrderOf(100).assembly()
                productionFixture.사이클(assembly, count = 40, from = at(25, 7, 0), everySec = 30)

                // when
                productionResultFacade.recalculate(assembly.workOrderId)

                // then: 받침대는 1칸이다
                assertThat(productionFixture.실적들())
                    .extracting("itemCode", "cycleCount", "producedQty", "goodQty")
                    .containsExactly(tuple("F-LH", 40L, 40L, 40L))
            }

            @Test
            fun `사이클이 없는 작업지시는 실적이 생기지 않고 상태도 그대로다`() {
                // given: 설비에 내려가기만 했다
                val molding = planOrderOf(100).molding()

                // when
                productionResultFacade.recalculate(molding.workOrderId)

                // then
                assertThat(productionFixture.실적들()).isEmpty()
                assertThat(planningFixture.작업지시들()).extracting("status").containsOnly("RELEASED")
                assertThat(planningFixture.생산오더들()).extracting("status").containsOnly("PLANNED")
            }

            @Test
            fun `불량 기록이 사이클보다 먼저 들어와 만든 수량보다 많으면 양품은 0 이다`() {
                // given: 사이클 하나(2개)에 불량 5개. 사이클이 마저 들어오면 다음 계산에서 맞춰진다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 1, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 5, detectedAt = at(24, 7, 5))

                // when
                productionResultFacade.recalculate(molding.workOrderId)

                // then
                assertThat(productionFixture.실적들()).extracting("producedQty", "defectQty", "goodQty").containsExactly(tuple(2L, 5L, 0L))
            }

            @Test
            fun `두 교대에 걸친 작업지시는 실적이 둘이다`() {
                // given: 하루를 꽉 채우는 작업(3,680개). 주간에 880사이클, 야간에 960사이클을 찍었다
                val molding = planOrderOf(10000).molding()
                productionFixture.사이클(molding, count = 880, from = at(24, 7, 0))
                productionFixture.사이클(molding, count = 960, from = at(24, 18, 0))
                productionFixture.불량(molding, qty = 20, detectedAt = at(24, 12, 0))
                productionFixture.불량(molding, qty = 16, detectedAt = at(24, 23, 0))

                // when
                productionResultFacade.recalculate(molding.workOrderId)

                // then
                assertThat(productionFixture.실적들())
                    .extracting("workDate", "shiftName", "cycleCount", "producedQty", "defectQty", "goodQty")
                    .containsExactly(
                        tuple(day(24), "주간", 880L, 1760L, 20L, 1740L),
                        tuple(day(24), "야간", 960L, 1920L, 16L, 1904L),
                    )
            }

            @Test
            fun `자정을 넘긴 새벽의 사이클은 그 작업지시의 야간 실적에 들어간다`() {
                // given: 화요일 작업일의 작업지시에 수요일 03시의 사이클이 있다
                val molding = planOrderOf(10000).molding()
                productionFixture.사이클(molding, count = 1, from = LocalDateTime.of(2026, 11, 25, 3, 0))

                // when
                productionResultFacade.recalculate(molding.workOrderId)

                // then
                assertThat(productionFixture.실적들()).extracting("workDate", "shiftName", "cycleCount").containsExactly(tuple(day(24), "야간", 1L))
            }

            @Test
            fun `경계의 시각은 시작하는 교대에 든다`() {
                // given: 06시 정각과 18시 정각에 하나씩 찍혔다
                val molding = planOrderOf(10000).molding()
                productionFixture.사이클(molding, count = 1, from = at(24, 6, 0))
                productionFixture.사이클(molding, count = 1, from = at(24, 18, 0))

                // when
                productionResultFacade.recalculate(molding.workOrderId)

                // then: 06:00:00 은 주간, 18:00:00 은 야간이다
                assertThat(productionFixture.실적들()).extracting("shiftName", "cycleCount").containsExactly(tuple("주간", 1L), tuple("야간", 1L))
            }

            @Test
            fun `작업일 밖에 찍힌 사이클은 세지 않는다`() {
                // given: 화요일 작업지시의 번호가 적힌 사이클이 작업일이 끝난 수요일 06시 정각에 찍혔다
                val molding = planOrderOf(10000).molding()
                productionFixture.사이클(molding, count = 1, from = at(24, 7, 0))
                productionFixture.사이클(molding, count = 1, from = at(25, 6, 0))

                // when
                productionResultFacade.recalculate(molding.workOrderId)

                // then
                assertThat(productionFixture.실적들()).extracting("shiftName", "cycleCount").containsExactly(tuple("주간", 1L))
            }

            @Test
            fun `찍은 것이 없는 교대에 발견한 불량은 마지막으로 찍은 교대에 넣는다`() {
                // given: 주간 07:39 에 다 찍고 끝났다. 야간에는 찍은 것이 없는데 18:05 에 은줄 3개가 발견됐다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 52, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 3, detectedAt = at(24, 18, 5))

                // when
                productionResultFacade.recalculate(molding.workOrderId)

                // then: 야간의 실적은 생기지 않고, 불량은 주간의 양품에서 빠진다
                assertThat(productionFixture.실적들())
                    .extracting("shiftName", "producedQty", "defectQty", "goodQty")
                    .containsExactly(tuple("주간", 104L, 3L, 101L))
            }

            @Test
            fun `작업일이 끝난 뒤에 발견한 불량은 마지막으로 찍은 교대에 넣는다`() {
                // given: 화요일 주간과 야간에 찍었다. 마지막에 찍은 것의 불량 3개가 수요일 06:05 에 발견됐다
                val molding = planOrderOf(10000).molding()
                productionFixture.사이클(molding, count = 880, from = at(24, 7, 0))
                productionFixture.사이클(molding, count = 960, from = at(24, 18, 0))
                productionFixture.불량(molding, qty = 3, detectedAt = at(25, 6, 5))

                // when
                productionResultFacade.recalculate(molding.workOrderId)

                // then: 시와 분만 보면 주간이지만 이 작업지시의 주간이 아니다. 야간의 양품에서 빠진다
                assertThat(productionFixture.실적들())
                    .extracting("shiftName", "defectQty", "goodQty")
                    .containsExactly(tuple("주간", 0L, 1760L), tuple("야간", 3L, 1917L))
            }

            @Test
            fun `교대가 찍은 것보다 많은 불량은 앞의 교대로 넘겨 양품의 합이 맞게 한다`() {
                // given: 주간에 1,000개를 찍고 야간에는 4개만 찍었다. 주간에 찍은 것의 불량 10개가 야간에 발견됐다
                val molding = planOrderOf(10000).molding()
                productionFixture.사이클(molding, count = 500, from = at(24, 7, 0))
                productionFixture.사이클(molding, count = 2, from = at(24, 18, 0))
                productionFixture.불량(molding, qty = 10, detectedAt = at(24, 18, 20))

                // when
                productionResultFacade.recalculate(molding.workOrderId)

                // then: 양품의 합은 1,004 - 10 = 994 다
                assertThat(productionFixture.실적들())
                    .extracting("shiftName", "producedQty", "defectQty", "goodQty")
                    .containsExactly(tuple("주간", 1000L, 6L, 994L), tuple("야간", 4L, 4L, 0L))
            }

            @Test
            fun `앞의 교대에서 넘친 불량은 뒤의 교대의 양품에서 빼지 않는다`() {
                // given: 주간의 사이클이 아직 2번(4개)만 들어왔는데 주간에 불량 10개가 발견됐다. 야간에는 100번(200개)을 찍었다
                val molding = planOrderOf(10000).molding()
                productionFixture.사이클(molding, count = 2, from = at(24, 7, 0))
                productionFixture.사이클(molding, count = 100, from = at(24, 18, 0))
                productionFixture.불량(molding, qty = 10, detectedAt = at(24, 7, 5))

                // when
                productionResultFacade.recalculate(molding.workOrderId)

                // then: 주간에 발견한 불량은 야간에 만든 것에서 나올 수 없다. 주간의 사이클이 마저 들어오면 맞춰진다
                assertThat(productionFixture.실적들())
                    .extracting("shiftName", "producedQty", "defectQty", "goodQty")
                    .containsExactly(tuple("주간", 4L, 10L, 0L), tuple("야간", 200L, 0L, 200L))
            }

            @Test
            fun `첫 사이클이 세어지면 작업지시는 도는 중, 그 생산오더는 진행 중이 된다`() {
                // given: 사출 작업지시에 사이클 하나가 찍혔다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 1, from = at(24, 7, 0))

                // when
                productionResultFacade.recalculate(molding.workOrderId)

                // then: 조립 쪽은 아직 그대로다
                assertThat(planningFixture.작업지시들()).extracting("itemCode", "status")
                    .containsExactly(tuple("S-LH", "RUNNING"), tuple("F-LH", "RELEASED"))
                assertThat(planningFixture.생산오더들()).extracting("itemCode", "status")
                    .containsExactly(tuple("F-LH", "PLANNED"), tuple("S-LH", "IN_PROGRESS"))
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 작업지시면 알린다`() {
                // given: 작업지시가 없다

                // when & then
                assertThatThrownBy { productionResultFacade.recalculate(999_999_999) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(WORK_ORDER_NOT_FOUND)
            }
        }
    }

    @Nested
    @DisplayName("recalculateActive - 진행 중인 작업지시를 모두 다시 계산한다")
    inner class RecalculateActive {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `작업일이 오늘까지인 작업지시만 다시 계산한다`() {
                // given: 화요일의 사출과 수요일의 조립이 설비에 내려가 있다. 사출에 사이클 30개가 찍혔다
                val planned = planOrderOf(100)
                productionFixture.사이클(planned.molding(), count = 30, from = at(24, 7, 0))

                // when: 화요일 07:30 에 실행한다
                val result = productionResultFacade.recalculateActive(at(24, 7, 30))

                // then: 수요일의 조립은 아직 차례가 아니다
                assertThat(result.recalculatedCount).isEqualTo(1)
                assertThat(result.failed).isEmpty()
                assertThat(productionFixture.실적들()).extracting("itemCode", "goodQty").containsExactly(tuple("S-LH", 60L))
            }

            @Test
            fun `새벽에 실행하면 전날 작업일의 작업지시까지 본다`() {
                // given: 화요일 작업일의 작업지시에 수요일 03시의 사이클이 있다
                val planned = planOrderOf(10000)
                productionFixture.사이클(planned.molding(), count = 1, from = LocalDateTime.of(2026, 11, 25, 3, 0))

                // when: 수요일 03:30 은 아직 화요일 작업일이다. 수요일 작업일의 작업지시는 보지 않는다
                val result = productionResultFacade.recalculateActive(LocalDateTime.of(2026, 11, 25, 3, 30))

                // then
                assertThat(result.recalculatedCount).isEqualTo(1)
                assertThat(productionFixture.실적들()).extracting("workDate", "shiftName").containsExactly(tuple(day(24), "야간"))
            }

            @Test
            fun `진행 중인 작업지시가 없으면 아무것도 하지 않는다`() {
                // given: 작업지시가 없다

                // when
                val result = productionResultFacade.recalculateActive(at(24, 7, 30))

                // then
                assertThat(result.recalculatedCount).isZero()
                assertThat(result.failed).isEmpty()
            }
        }
    }

    /** 계획이 만든 작업지시들 가운데 첫 사출과 첫 조립을 가리킨다. */
    private inner class Planned {

        fun molding(): WorkOrderRef = productionFixture.작업지시("S-LH", day(24))

        fun assembly(): WorkOrderRef =
            productionFixture.작업지시("F-LH", planningFixture.작업지시들().first { it.itemCode == "F-LH" }.workDate)
    }

    // A사의 F-LH 주문 하나를 받아 계획까지 실행한다. 100개면 사출 104개(11-24)와 조립 100개(11-25)가 생긴다
    private fun planOrderOf(qty: Long): Planned {
        val line = NewSalesOrderLineDto(finishedId, "F-LH", qty, LocalDate.of(2026, 12, 4))
        salesOrderService.register(NewSalesOrderDto(customerId, null, LocalDateTime.of(2026, 11, 20, 9, 0), listOf(line)))
        planningFacade.plan()
        return Planned()
    }

    companion object {
        private fun day(dayOfMonth: Int): LocalDate = LocalDate.of(2026, 11, dayOfMonth)

        private fun at(
            dayOfMonth: Int,
            hour: Int,
            minute: Int,
            second: Int = 0,
        ): LocalDateTime = LocalDateTime.of(2026, 11, dayOfMonth, hour, minute, second)
    }
}
