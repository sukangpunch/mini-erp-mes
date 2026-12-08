package com.minierp.core.mes.production.facade

import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.flow.facade.PlanningFacade
import com.minierp.core.erp.planning.fixture.PlanningFixture
import com.minierp.core.mes.workorder.fixture.WorkOrderFixture
import com.minierp.core.mes.production.fixture.ProductionFixture
import com.minierp.core.mes.production.fixture.WorkOrderRef
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.stock.dto.internal.OverReservationDto
import com.minierp.core.erp.stock.exception.StockErrorCode.CORRECTION_EXCEEDS_STOCK
import com.minierp.core.erp.stock.exception.StockErrorCode.SEMI_STOCK_SHORT
import com.minierp.core.erp.stock.fixture.StockFixture
import com.minierp.core.erp.stock.service.StockService
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.WORK_ORDER_NOT_FOUND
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
 * 시나리오(docs/domain/scenarios/production-result.md)의 RES-01 ~ RES-10 과 조립 쪽(docs/domain/scenarios/assembly-shipment.md)의 ASM-01 ~ ASM-05 를 옮긴 것이다.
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
    lateinit var workOrderFixture: WorkOrderFixture

    @Autowired
    lateinit var productionFixture: ProductionFixture

    @Autowired
    lateinit var stockFixture: StockFixture

    @Autowired
    lateinit var stockService: StockService

    private var customerId: Long = 0
    private var finishedId: Long = 0
    private var semiId: Long = 0

    @BeforeEach
    fun `작은 공장과 교대, 불량 유형을 넣는다`() {
        customerId = masterFixture.고객("A사")
        finishedId = masterFixture.완제품("F-LH")
        semiId = masterFixture.반제품("S-LH")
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
                assertThat(workOrderFixture.작업지시들()).extracting("status").containsOnly("RELEASED")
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
                assertThat(workOrderFixture.작업지시들()).extracting("itemCode", "status")
                    .containsExactly(tuple("S-LH", "RUNNING"), tuple("F-LH", "RELEASED"))
                assertThat(planningFixture.생산오더들()).extracting("itemCode", "status")
                    .containsExactly(tuple("F-LH", "PLANNED"), tuple("S-LH", "IN_PROGRESS"))
            }

            @Test
            fun `지시한 수량을 다 만들면 작업지시가 끝나고 실적이 마감된다`() {
                // given: 사출 작업지시(104개)에 사이클 52개가 찍혔고 불량은 2개다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 52, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 2, detectedAt = at(24, 7, 10))

                // when: 주간이 끝나기 전이다
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 7, 40))

                // then
                assertThat(productionFixture.실적들())
                    .extracting("producedQty", "goodQty", "status")
                    .containsExactly(tuple(104L, 102L, "CLOSED"))
                assertThat(workOrderFixture.작업지시들()).extracting("itemCode", "status")
                    .containsExactly(tuple("S-LH", "CLOSED"), tuple("F-LH", "RELEASED"))
            }

            @Test
            fun `양품이 모자라도 지시한 수량을 다 만들면 끝난다`() {
                // given: 불량이 6개라 양품이 98개다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 52, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 6, detectedAt = at(24, 7, 10))

                // when
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 7, 40))

                // then
                assertThat(productionFixture.실적들()).extracting("goodQty", "status").containsExactly(tuple(98L, "CLOSED"))
                assertThat(workOrderFixture.작업지시들()).extracting("itemCode", "status").first().isEqualTo(tuple("S-LH", "CLOSED"))
            }

            @Test
            fun `덜 만들었고 작업일이 끝나지 않았으면 작업지시는 도는 중이고 실적은 열려 있다`() {
                // given: 사이클 51개(102개)
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 51, from = at(24, 7, 0))

                // when
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 7, 40))

                // then
                assertThat(productionFixture.실적들()).extracting("status").containsExactly("OPEN")
                assertThat(workOrderFixture.작업지시들()).extracting("itemCode", "status").first().isEqualTo(tuple("S-LH", "RUNNING"))
            }

            @Test
            fun `지시한 것보다 더 찍혔으면 있는 그대로 적고 끝낸다`() {
                // given: 사이클 53개(106개)
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 53, from = at(24, 7, 0))

                // when
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 7, 45))

                // then
                assertThat(productionFixture.실적들()).extracting("producedQty", "status").containsExactly(tuple(106L, "CLOSED"))
            }

            @Test
            fun `작업일이 끝나면 다 못 만들었어도 만든 만큼으로 끝난다`() {
                // given: 큰 작업이 화요일 주간에 880사이클만 찍고 멈췄다
                val molding = planOrderOf(10000).molding()
                productionFixture.사이클(molding, count = 880, from = at(24, 7, 0))

                // when: 수요일 06시가 지났다
                productionResultFacade.recalculate(molding.workOrderId, now = at(25, 6, 0, 1))

                // then
                assertThat(productionFixture.실적들()).extracting("producedQty", "status").containsExactly(tuple(1760L, "CLOSED"))
                assertThat(workOrderFixture.작업지시들()).extracting("workDate", "status").first().isEqualTo(tuple(day(24), "CLOSED"))
            }

            @Test
            fun `작업일이 끝나지 않았으면 덜 만든 작업지시는 그대로다`() {
                // given
                val molding = planOrderOf(10000).molding()
                productionFixture.사이클(molding, count = 880, from = at(24, 7, 0))

                // when: 수요일 05시다
                productionResultFacade.recalculate(molding.workOrderId, now = at(25, 5, 0))

                // then: 주간은 18시에 끝나 마감되지만 작업지시는 도는 중이다
                assertThat(workOrderFixture.작업지시들()).extracting("workDate", "status").first().isEqualTo(tuple(day(24), "RUNNING"))
            }

            @Test
            fun `한 번도 돌지 못한 작업지시도 작업일이 끝나면 끝난다`() {
                // given: 사이클이 하나도 없다
                val molding = planOrderOf(100).molding()

                // when
                productionResultFacade.recalculate(molding.workOrderId, now = at(25, 6, 0, 1))

                // then: 실적도 재고의 변화도 없다
                assertThat(workOrderFixture.작업지시들()).extracting("itemCode", "status").first().isEqualTo(tuple("S-LH", "CLOSED"))
                assertThat(productionFixture.실적들()).isEmpty()
                assertThat(stockFixture.이동들()).isEmpty()
            }

            @Test
            fun `작업지시가 끝나면 양품만큼 재고가 늘고 생산 입고가 남는다`() {
                // given: S-LH 의 재고는 없다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 52, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 2, detectedAt = at(24, 7, 10))

                // when
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 7, 40))

                // then
                assertThat(stockFixture.현재고(semiId)).isEqualTo(102L)
                assertThat(stockFixture.이동들()).extracting("itemCode", "movementType", "qty")
                    .containsExactly(tuple("S-LH", "PRODUCTION", 102L))
            }

            @Test
            fun `교대가 끝나면 그 교대의 실적이 마감되고 작업지시는 계속 돈다`() {
                // given: 큰 작업이 주간에 880사이클(불량 20개), 야간에 들어서 10사이클을 찍었다
                val molding = planOrderOf(10000).molding()
                productionFixture.사이클(molding, count = 880, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 20, detectedAt = at(24, 12, 0))
                productionFixture.사이클(molding, count = 10, from = at(24, 18, 0))

                // when: 18시가 지났다
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 18, 30))

                // then
                assertThat(productionFixture.실적들())
                    .extracting("shiftName", "goodQty", "status")
                    .containsExactly(tuple("주간", 1740L, "CLOSED"), tuple("야간", 20L, "OPEN"))
                assertThat(stockFixture.현재고(semiId)).isEqualTo(1740L)
                assertThat(workOrderFixture.작업지시들()).extracting("workDate", "status").first().isEqualTo(tuple(day(24), "RUNNING"))
            }

            @Test
            fun `마감 전에는 재고가 늘지 않는다`() {
                // given: 양품이 58개이고 작업지시는 도는 중이다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 30, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 2, detectedAt = at(24, 7, 10))

                // when
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 7, 30))

                // then
                assertThat(stockFixture.현재고(semiId)).isNull()
                assertThat(stockFixture.이동들()).isEmpty()
            }

            @Test
            fun `마감한 뒤에 다시 계산해도 재고는 한 번만 늘어난다`() {
                // given: 양품 102개로 마감됐다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 52, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 2, detectedAt = at(24, 7, 10))
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 7, 40))

                // when: 두 번 더 다시 계산한다
                repeat(2) { productionResultFacade.recalculate(molding.workOrderId, now = at(24, 8, 0)) }

                // then
                assertThat(stockFixture.현재고(semiId)).isEqualTo(102L)
                assertThat(stockFixture.이동들()).hasSize(1)
            }

            @Test
            fun `마감 뒤에 늦게 온 불량만큼 실적과 재고를 줄이고 정정을 남긴다`() {
                // given: 07:39 에 양품 102개로 마감돼 재고에 102개가 들어갔다. 07:42 에 은줄 3개가 기록됐다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 52, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 2, detectedAt = at(24, 7, 10))
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 7, 40))
                productionFixture.불량(molding, qty = 3, detectedAt = at(24, 7, 42))

                // when
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 7, 45))

                // then: 처음의 생산 입고는 그대로 남고 차이만큼 정정이 붙는다. 마감은 그대로다
                assertThat(productionFixture.실적들()).extracting("defectQty", "goodQty", "status").containsExactly(tuple(5L, 99L, "CLOSED"))
                assertThat(stockFixture.이동들()).extracting("movementType", "qty")
                    .containsExactly(tuple("PRODUCTION", 102L), tuple("ADJUSTMENT", -3L))
                assertThat(stockFixture.현재고(semiId)).isEqualTo(99L)
            }

            @Test
            fun `마감 뒤에 늦게 온 사이클만큼 재고를 늘린다`() {
                // given: 작업일이 끝나 51사이클(102개), 불량 2개, 양품 100개로 마감됐다. 뒤늦게 사이클 하나가 더 들어왔다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 51, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 2, detectedAt = at(24, 7, 10))
                productionResultFacade.recalculate(molding.workOrderId, now = at(25, 6, 0, 1))
                productionFixture.사이클(molding, count = 1, from = at(24, 7, 40))

                // when
                productionResultFacade.recalculate(molding.workOrderId, now = at(25, 6, 5))

                // then
                assertThat(productionFixture.실적들()).extracting("producedQty", "goodQty").containsExactly(tuple(104L, 102L))
                assertThat(stockFixture.이동들()).extracting("movementType", "qty")
                    .containsExactly(tuple("PRODUCTION", 100L), tuple("ADJUSTMENT", 2L))
                assertThat(stockFixture.현재고(semiId)).isEqualTo(102L)
            }

            @Test
            fun `마감 뒤에 달라진 것이 없으면 정정하지 않는다`() {
                // given: 양품 102개로 마감됐고 늦게 온 기록이 없다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 52, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 2, detectedAt = at(24, 7, 10))
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 7, 40))

                // when
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 9, 0))

                // then
                assertThat(stockFixture.이동들()).extracting("movementType").containsExactly("PRODUCTION")
            }

            @Test
            fun `정정으로 양품이 줄면 그 수주 줄 몫의 예약도 줄고 생산오더가 다시 열린다`() {
                // given: 양품 100개로 마감돼 100개를 예약했고 생산오더가 끝났다. 늦게 온 불량 3개로 양품이 97개가 된다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 52, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 4, detectedAt = at(24, 7, 10))
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 7, 40))
                productionFixture.불량(molding, qty = 3, detectedAt = at(24, 7, 42))

                // when
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 7, 45))

                // then: 예약이 재고보다 많은 채로 남지 않고, 모자란 3개가 드러난다
                assertThat(stockFixture.현재고(semiId)).isEqualTo(97L)
                assertThat(stockFixture.예약들().sumOf { it.qty }).isEqualTo(97L)
                assertThat(stockFixture.쓸_수_있는_재고(semiId)).isEqualTo(0L)
                assertThat(planningFixture.생산오더들()).extracting("itemCode", "status").last().isEqualTo(tuple("S-LH", "IN_PROGRESS"))
                assertThat(productionResultFacade.findShortageQty(productionFixture.생산오더("S-LH"))).isEqualTo(3L)
            }

            @Test
            fun `줄일 재고를 다른 주문이 잡아 두었어도 정정은 반영하고 예약 초과를 드러낸다`() {
                // given: A사 몫으로 100개가 예약되고 남은 2개를 B사의 계획이 잡았다. 그 뒤에 늦게 온 불량 3개로 양품이 99개가 된다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 52, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 2, detectedAt = at(24, 7, 10))
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 7, 40))
                salesOrderService.register(
                    NewSalesOrderDto(masterFixture.고객("B사"), null, LocalDateTime.of(2026, 11, 20, 10, 0), listOf(NewSalesOrderLineDto(finishedId, "F-LH", 100, LocalDate.of(2026, 12, 4)))),
                )
                planningFacade.plan()
                productionFixture.불량(molding, qty = 3, detectedAt = at(24, 7, 42))

                // when
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 7, 45))

                // then: 장부는 실물(99)에 맞고, A사 몫은 99개로 줄고, B사의 2개는 그대로라 예약이 2개 넘친다(RES-08-6)
                assertThat(stockFixture.현재고(semiId)).isEqualTo(99L)
                assertThat(stockFixture.예약들()).filteredOn { it.itemCode == "S-LH" && it.status == "ACTIVE" }.extracting("source", "qty")
                    .containsExactlyInAnyOrder(tuple("FROM_PRODUCTION", 99L), tuple("FROM_STOCK", 2L))
                assertThat(stockService.findOverReservations()).extracting("itemId", "overQty").containsExactly(tuple(semiId, 2L))
                assertThat(productionResultFacade.findShortageQty(productionFixture.생산오더("S-LH"))).isEqualTo(1L)
            }

            @Test
            fun `마감된 교대의 실적에 늦게 온 사이클도 정정한다`() {
                // given: 큰 작업의 주간 실적이 18:00 에 양품 1,740개로 마감됐다. 17:59 에 찍힌 사이클 하나가 18:02 에 들어왔다
                val molding = planOrderOf(10000).molding()
                productionFixture.사이클(molding, count = 880, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 20, detectedAt = at(24, 12, 0))
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 18, 1))
                productionFixture.사이클(molding, count = 1, from = at(24, 17, 59))

                // when
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 18, 3))

                // then: 작업지시는 계속 돈다
                assertThat(productionFixture.실적들()).extracting("shiftName", "producedQty", "goodQty", "status")
                    .containsExactly(tuple("주간", 1762L, 1742L, "CLOSED"))
                assertThat(stockFixture.이동들()).extracting("movementType", "qty")
                    .containsExactly(tuple("PRODUCTION", 1740L), tuple("ADJUSTMENT", 2L))
                assertThat(workOrderFixture.작업지시들()).extracting("workDate", "status").first().isEqualTo(tuple(day(24), "RUNNING"))
            }

            @Test
            fun `양품이 없는 교대가 끝나면 실적만 마감되고 이동은 남지 않는다`() {
                // given: 주간에 4개를 찍었는데 모두 불량이다
                val molding = planOrderOf(10000).molding()
                productionFixture.사이클(molding, count = 2, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 4, detectedAt = at(24, 7, 10))

                // when: 18시가 지났다
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 18, 1))

                // then
                assertThat(productionFixture.실적들()).extracting("goodQty", "status").containsExactly(tuple(0L, "CLOSED"))
                assertThat(stockFixture.이동들()).isEmpty()
            }

            @Test
            fun `완제품이 들어오면 그 수주 줄 몫으로 예약해 쓸 수 있는 재고는 늘지 않는다`() {
                // given: 사출이 마감돼 성형품이 있고, 조립 작업지시(100개)가 다 찍었다
                val planned = planOrderOf(100)
                closeMolding(planned)
                val assembly = planned.assembly()
                productionFixture.사이클(assembly, count = 100, from = at(25, 7, 0), everySec = 30)

                // when
                productionResultFacade.recalculate(assembly.workOrderId, now = at(25, 8, 0))

                // then
                assertThat(stockFixture.현재고(finishedId)).isEqualTo(100L)
                assertThat(stockFixture.쓸_수_있는_재고(finishedId)).isEqualTo(0L)
                assertThat(stockFixture.예약들()).filteredOn { it.itemCode == "F-LH" }.extracting("qty", "source")
                    .containsExactly(tuple(100L, "FROM_PRODUCTION"))
            }

            @Test
            fun `성형품이 들어오면 그 수주 줄의 조립에 필요한 만큼만 예약한다`() {
                // given: 양품 102개. 조립에는 100개가 필요하다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 52, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 2, detectedAt = at(24, 7, 10))

                // when
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 7, 40))

                // then
                assertThat(stockFixture.예약들()).extracting("itemCode", "qty", "source")
                    .containsExactly(tuple("S-LH", 100L, "FROM_PRODUCTION"))
                assertThat(stockFixture.쓸_수_있는_재고(semiId)).isEqualTo(2L)
            }

            @Test
            fun `다른 주문의 계획은 예약된 성형품을 가져가지 못한다`() {
                // given: A사의 성형품 102개 가운데 100개가 예약됐다. B사가 F-LH 100개를 주문했다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 52, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 2, detectedAt = at(24, 7, 10))
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 7, 40))
                val otherCustomerId = masterFixture.고객("B사")
                salesOrderService.register(
                    NewSalesOrderDto(otherCustomerId, null, LocalDateTime.of(2026, 11, 20, 10, 0), listOf(NewSalesOrderLineDto(finishedId, "F-LH", 100, LocalDate.of(2026, 12, 4)))),
                )

                // when
                planningFacade.plan()

                // then: B사는 쓸 수 있는 2개만 재고에서 잡는다
                assertThat(stockFixture.예약들()).filteredOn { it.source == "FROM_STOCK" }.extracting("itemCode", "qty")
                    .containsExactly(tuple("S-LH", 2L))
            }

            @Test
            fun `양품이 모자라면 있는 만큼만 예약한다`() {
                // given: 양품 98개. 조립에는 100개가 필요하다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 52, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 6, detectedAt = at(24, 7, 10))

                // when
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 7, 40))

                // then
                assertThat(stockFixture.예약들()).extracting("qty").containsExactly(98L)
                assertThat(stockFixture.쓸_수_있는_재고(semiId)).isEqualTo(0L)
            }

            @Test
            fun `계획할 때 재고로 채운 만큼은 빼고 예약한다`() {
                // given: 완제품 재고 30개를 계획이 예약했고 70개를 조립하기로 했다. 사출이 마감돼 성형품이 있고 조립이 70개를 다 찍었다
                stockFixture.재고(finishedId, onHandQty = 30)
                val planned = planOrderOf(100)
                closeMolding(planned)
                val assembly = planned.assembly()
                productionFixture.사이클(assembly, count = 70, from = at(25, 7, 0), everySec = 30)

                // when
                productionResultFacade.recalculate(assembly.workOrderId, now = at(25, 8, 0))

                // then: 그 수주 줄의 완제품 예약은 모두 100개다
                assertThat(stockFixture.예약들()).filteredOn { it.itemCode == "F-LH" }.extracting("qty", "source")
                    .containsExactlyInAnyOrder(tuple(30L, "FROM_STOCK"), tuple(70L, "FROM_PRODUCTION"))
            }

            @Test
            fun `여러 번에 나눠 들어와도 필요한 만큼까지만 예약한다`() {
                // given: 조립에 성형품 100개가 필요하다. 주간에 60개를 만들고 18시가 지나 마감됐다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 30, from = at(24, 17, 0), everySec = 60)
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 18, 1))
                productionFixture.사이클(molding, count = 22, from = at(24, 18, 10))

                // when: 야간에 44개를 더 만들어 104개를 채웠다
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 18, 30))

                // then: 주간에 60개, 야간에 40개를 예약해 모두 100개다. 남은 4개는 쓸 수 있다
                assertThat(stockFixture.예약들()).extracting("qty").containsExactly(60L, 40L)
                assertThat(stockFixture.쓸_수_있는_재고(semiId)).isEqualTo(4L)
            }

            @Test
            fun `작업지시가 모두 끝나고 양품이 필요한 만큼이면 생산오더가 끝난다`() {
                // given: 사출 생산오더의 필요 수량은 100개다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 52, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 2, detectedAt = at(24, 7, 10))

                // when
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 7, 40))

                // then
                assertThat(planningFixture.생산오더들()).extracting("itemCode", "status")
                    .containsExactly(tuple("F-LH", "PLANNED"), tuple("S-LH", "COMPLETED"))
            }

            @Test
            fun `양품이 모자라면 생산오더는 끝나지 않은 채로 남는다`() {
                // given: 양품 98개로 하나뿐인 작업지시가 끝났다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 52, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 6, detectedAt = at(24, 7, 10))

                // when
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 7, 40))

                // then: 추가 작업지시는 생기지 않는다
                assertThat(planningFixture.생산오더들()).extracting("itemCode", "status").last().isEqualTo(tuple("S-LH", "IN_PROGRESS"))
                assertThat(workOrderFixture.작업지시들()).hasSize(2)
            }

            @Test
            fun `작업지시가 여럿이면 마지막 것이 끝나야 생산오더가 끝난다`() {
                // given: 사흘짜리 생산오더(필요 10,000개)의 첫날 작업지시가 기계가 멈추지 않아 10,200개를 찍었다
                val molding = planOrderOf(10000).molding()
                productionFixture.사이클(molding, count = 5100, from = at(24, 6, 0), everySec = 10)

                // when
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 21, 0))

                // then: 양품의 합은 이미 넘었지만 남은 작업지시가 있다
                assertThat(planningFixture.생산오더들()).extracting("itemCode", "status").last().isEqualTo(tuple("S-LH", "IN_PROGRESS"))
            }

            @Test
            fun `조립 작업지시가 끝나면 완제품이 들어오고 성형품이 나간다`() {
                // given: 화요일 사출이 성형품 102개를 마감해 A사 몫으로 100개를 예약했다. 수요일 조립이 100번 찍었고 불량은 2개다
                val planned = planOrderOf(100)
                closeMolding(planned)
                val assembly = planned.assembly()
                productionFixture.사이클(assembly, count = 100, from = at(25, 7, 0), everySec = 30)
                productionFixture.불량(assembly, qty = 2, detectedAt = at(25, 7, 50))

                // when
                productionResultFacade.recalculate(assembly.workOrderId, now = at(25, 7, 55))

                // then: ASM-01-1. 완제품 98개가 들어와 A사 몫으로 예약되고, 성형품 100개가 나가 A사 몫의 성형품 예약이 소비된다
                assertThat(productionFixture.실적들()).filteredOn { it.itemCode == "F-LH" }
                    .extracting("producedQty", "goodQty", "status").containsExactly(tuple(100L, 98L, "CLOSED"))
                assertThat(stockFixture.현재고(finishedId)).isEqualTo(98L)
                assertThat(stockFixture.현재고(semiId)).isEqualTo(2L)
                assertThat(stockFixture.이동들()).extracting("itemCode", "movementType", "qty")
                    .containsExactly(tuple("S-LH", "PRODUCTION", 102L), tuple("F-LH", "PRODUCTION", 98L), tuple("S-LH", "CONSUMPTION", -100L))
                assertThat(stockFixture.예약들()).extracting("itemCode", "qty", "source", "status")
                    .containsExactly(tuple("F-LH", 98L, "FROM_PRODUCTION", "ACTIVE"), tuple("S-LH", 100L, "FROM_PRODUCTION", "CONSUMED"))
                assertThat(stockFixture.예약된_수(semiId)).isZero()
            }

            @Test
            fun `불량 난 조립품도 성형품을 썼다`() {
                // given: 조립이 100번 찍었고 불량이 5개다
                val planned = planOrderOf(100)
                closeMolding(planned)
                val assembly = planned.assembly()
                productionFixture.사이클(assembly, count = 100, from = at(25, 7, 0), everySec = 30)
                productionFixture.불량(assembly, qty = 5, detectedAt = at(25, 7, 50))

                // when
                productionResultFacade.recalculate(assembly.workOrderId, now = at(25, 7, 55))

                // then: ASM-01-2. 성형품은 양품 95개가 아니라 만든 100개만큼 빠진다
                assertThat(stockFixture.이동들()).extracting("itemCode", "movementType", "qty").last().isEqualTo(tuple("S-LH", "CONSUMPTION", -100L))
                assertThat(stockFixture.현재고(finishedId)).isEqualTo(95L)
            }

            @Test
            fun `조립의 교대가 끝나면 그 교대 몫의 성형품만 뺀다`() {
                // given: 조립 작업지시가 수요일 주간에 60번 찍었다
                val planned = planOrderOf(100)
                closeMolding(planned)
                val assembly = planned.assembly()
                productionFixture.사이클(assembly, count = 60, from = at(25, 16, 0), everySec = 60)

                // when: 18시가 지났다
                productionResultFacade.recalculate(assembly.workOrderId, now = at(25, 18, 30))

                // then: ASM-01-3. 쓴 60개만큼 성형품 예약이 소비되고 남은 40개는 잡아 둔 채다. 작업지시는 계속 돈다
                assertThat(stockFixture.현재고(semiId)).isEqualTo(42L)
                assertThat(stockFixture.이동들()).extracting("itemCode", "movementType", "qty").last().isEqualTo(tuple("S-LH", "CONSUMPTION", -60L))
                assertThat(stockFixture.예약들()).filteredOn { it.itemCode == "S-LH" }.extracting("qty", "status")
                    .containsExactly(tuple(40L, "ACTIVE"), tuple(60L, "CONSUMED"))
                assertThat(stockFixture.예약된_수(semiId)).isEqualTo(40L)
                assertThat(workOrderFixture.작업지시들()).extracting("itemCode", "status").last().isEqualTo(tuple("F-LH", "RUNNING"))
            }

            @Test
            fun `조립 실적을 마감하기 전에는 성형품이 빠지지 않는다`() {
                // given: 조립 작업지시가 40번 찍었고 교대도 작업지시도 끝나지 않았다
                val planned = planOrderOf(100)
                closeMolding(planned)
                val assembly = planned.assembly()
                productionFixture.사이클(assembly, count = 40, from = at(25, 7, 0), everySec = 30)

                // when
                productionResultFacade.recalculate(assembly.workOrderId, now = at(25, 7, 30))

                // then: ASM-01-4. A사 몫으로 예약돼 있어 다른 주문은 2개만 쓸 수 있다
                assertThat(stockFixture.현재고(semiId)).isEqualTo(102L)
                assertThat(stockFixture.쓸_수_있는_재고(semiId)).isEqualTo(2L)
                assertThat(stockFixture.이동들()).extracting("movementType").containsOnly("PRODUCTION")
            }

            @Test
            fun `기다리던 성형품 기록이 들어오면 조립 마감이 함께 맞춰진다`() {
                // given: 사출의 주간 60개만 마감되고 야간 44개는 아직이라 조립 마감이 막혔다
                val planned = planOrderOf(100)
                val molding = planned.molding()
                productionFixture.사이클(molding, count = 30, from = at(24, 16, 0), everySec = 60)
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 18, 1))
                productionFixture.사이클(molding, count = 22, from = at(24, 18, 10))
                val assembly = planned.assembly()
                productionFixture.사이클(assembly, count = 100, from = at(25, 7, 0), everySec = 30)
                assertThatThrownBy { productionResultFacade.recalculate(assembly.workOrderId, now = at(25, 7, 55)) }
                    .isInstanceOf(BusinessException::class.java)
                productionResultFacade.recalculate(molding.workOrderId, now = at(25, 7, 58))

                // when
                productionResultFacade.recalculate(assembly.workOrderId, now = at(25, 8, 0))

                // then: ASM-02-2. 성형품 −100 과 완제품 +100 이 함께 들어간다
                assertThat(productionFixture.실적들()).filteredOn { it.itemCode == "F-LH" }.extracting("goodQty", "status")
                    .containsExactly(tuple(100L, "CLOSED"))
                assertThat(stockFixture.이동들()).extracting("itemCode", "movementType", "qty").containsExactly(
                    tuple("S-LH", "PRODUCTION", 60L),
                    tuple("S-LH", "PRODUCTION", 44L),
                    tuple("F-LH", "PRODUCTION", 100L),
                    tuple("S-LH", "CONSUMPTION", -100L),
                )
                assertThat(stockFixture.현재고(semiId)).isEqualTo(4L)
            }

            @Test
            fun `다른 주문 몫까지 쓴 뒤에 들어온 성형품은 그 주문 몫으로 잡고 예약 초과를 드러낸다`() {
                // given: B사 몫으로 잡힌 성형품 50개가 있다. A사 사출의 주간 50개가 마감됐고, A사 조립이 100개를 써서 B사 몫까지 썼다
                val planned = planOrderOf(100)
                stockFixture.재고(semiId, onHandQty = 50, reservedQty = 50)
                val molding = planned.molding()
                productionFixture.사이클(molding, count = 25, from = at(24, 16, 0), everySec = 60)
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 18, 1))
                productionFixture.사이클(molding, count = 27, from = at(24, 18, 10))
                val assembly = planned.assembly()
                productionFixture.사이클(assembly, count = 100, from = at(25, 7, 0), everySec = 30)
                productionResultFacade.recalculate(assembly.workOrderId, now = at(25, 7, 55))

                // when: A사 사출의 야간 54개가 마감된다
                productionResultFacade.recalculate(molding.workOrderId, now = at(25, 8, 0))

                // then: ASM-02-3. 계산은 멈추지 않고 넘친 예약이 드러난다
                assertThat(stockFixture.현재고(semiId)).isEqualTo(54L)
                assertThat(stockFixture.예약된_수(semiId)).isEqualTo(100L)
                assertThat(stockService.findOverReservations()).containsExactly(OverReservationDto(semiId, 46))
            }

            @Test
            fun `그 수주 줄 몫의 성형품 예약보다 많이 쓰면 나머지는 남는 성형품에서 쓴다`() {
                // given: 사출의 양품이 98개라 A사 몫 성형품 예약이 98개다. 누구의 몫도 아닌 성형품 2개가 따로 있다
                val planned = planOrderOf(100)
                stockFixture.재고(semiId, onHandQty = 2)
                closeMolding(planned, defectQty = 6)
                val assembly = planned.assembly()
                productionFixture.사이클(assembly, count = 100, from = at(25, 7, 0), everySec = 30)

                // when
                productionResultFacade.recalculate(assembly.workOrderId, now = at(25, 7, 55))

                // then: ASM-03-2. 100개가 빠지고 A사 몫 예약 98개가 소비된다
                assertThat(stockFixture.현재고(semiId)).isZero()
                assertThat(stockFixture.예약들()).filteredOn { it.itemCode == "S-LH" }.extracting("qty", "status")
                    .containsExactly(tuple(98L, "CONSUMED"))
                assertThat(stockFixture.예약된_수(semiId)).isZero()
            }

            @Test
            fun `마감한 조립 실적에 늦게 온 사이클은 완제품과 성형품을 함께 정정한다`() {
                // given: 조립이 99번 찍고 작업일이 끝나 마감됐다(양품 97, 성형품 99개 사용). 뒤늦게 사이클 하나가 더 들어왔다
                val planned = planOrderOf(100)
                closeMolding(planned)
                val assembly = planned.assembly()
                productionFixture.사이클(assembly, count = 99, from = at(25, 7, 0), everySec = 30)
                productionFixture.불량(assembly, qty = 2, detectedAt = at(25, 7, 50))
                productionResultFacade.recalculate(assembly.workOrderId, now = at(26, 6, 0, 1))
                productionFixture.사이클(assembly, count = 1, from = at(25, 8, 0))

                // when
                productionResultFacade.recalculate(assembly.workOrderId, now = at(26, 6, 5))

                // then: ASM-04-1
                assertThat(stockFixture.이동들()).extracting("itemCode", "movementType", "qty").containsExactly(
                    tuple("S-LH", "PRODUCTION", 102L),
                    tuple("F-LH", "PRODUCTION", 97L),
                    tuple("S-LH", "CONSUMPTION", -99L),
                    tuple("S-LH", "ADJUSTMENT", -1L),
                    tuple("F-LH", "ADJUSTMENT", 1L),
                )
                assertThat(stockFixture.현재고(semiId)).isEqualTo(2L)
                assertThat(stockFixture.현재고(finishedId)).isEqualTo(98L)
                assertThat(stockFixture.예약들()).extracting("itemCode", "qty", "status").containsExactly(
                    tuple("F-LH", 97L, "ACTIVE"),
                    tuple("F-LH", 1L, "ACTIVE"),
                    tuple("S-LH", 1L, "CONSUMED"),
                    tuple("S-LH", 99L, "CONSUMED"),
                )
                assertThat(stockFixture.예약된_수(semiId)).isZero()
            }

            @Test
            fun `마감한 조립 실적에 늦게 온 불량은 완제품만 정정한다`() {
                // given: 조립이 양품 98개로 마감됐다. 조립 불량 1개가 늦게 기록됐다
                val planned = planOrderOf(100)
                closeMolding(planned)
                val assembly = planned.assembly()
                productionFixture.사이클(assembly, count = 100, from = at(25, 7, 0), everySec = 30)
                productionFixture.불량(assembly, qty = 2, detectedAt = at(25, 7, 50))
                productionResultFacade.recalculate(assembly.workOrderId, now = at(25, 7, 55))
                productionFixture.불량(assembly, qty = 1, detectedAt = at(25, 8, 0))

                // when
                productionResultFacade.recalculate(assembly.workOrderId, now = at(25, 8, 5))

                // then: ASM-04-2. 성형품은 이미 만든 수량만큼 빠져 있어 그대로다
                assertThat(stockFixture.이동들()).extracting("itemCode", "movementType", "qty").last().isEqualTo(tuple("F-LH", "ADJUSTMENT", -1L))
                assertThat(stockFixture.현재고(finishedId)).isEqualTo(97L)
                assertThat(stockFixture.현재고(semiId)).isEqualTo(2L)
                assertThat(stockFixture.예약들()).filteredOn { it.itemCode == "F-LH" }.extracting("qty").containsExactly(97L)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `줄일 재고가 이미 쓰여 창고에 없으면 그 정정만 되돌리고 나머지 마감은 진행한다`() {
                // given: 도는 중인 사출 작업지시가 주간에 102개를 만들어 18시에 마감했다(A사 몫 100개 예약).
                // 그 100개를 조립이 이미 썼다. 주간의 불량 5개가 늦게 왔고, 야간에 2개를 더 찍어 104개를 채웠다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 51, from = at(24, 16, 0), everySec = 60)
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 18, 1))
                stockFixture.조립에_썼다(semiId, qty = 100)
                productionFixture.불량(molding, qty = 5, detectedAt = at(24, 17, 30))
                productionFixture.사이클(molding, count = 1, from = at(24, 18, 10))

                // when & then: 막힌 정정은 알린다(ASM-05)
                assertThatThrownBy { productionResultFacade.recalculate(molding.workOrderId, now = at(24, 18, 15)) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(CORRECTION_EXCEEDS_STOCK)

                // then: 주간의 정정은 되돌아가고, 야간은 마감돼 재고에 들어가고, 작업지시는 끝난다
                assertThat(productionFixture.실적들()).extracting("shiftName", "goodQty", "status")
                    .containsExactly(tuple("주간", 102L, "CLOSED"), tuple("야간", 2L, "CLOSED"))
                assertThat(stockFixture.이동들()).extracting("movementType", "qty").containsExactly(tuple("PRODUCTION", 102L), tuple("PRODUCTION", 2L))
                assertThat(workOrderFixture.작업지시들()).extracting("itemCode", "status").first().isEqualTo(tuple("S-LH", "CLOSED"))
            }

            @Test
            fun `조립이 쓴 성형품의 기록이 아직 장부에 없으면 조립 마감을 기다린다`() {
                // given: 조립 작업지시가 100번 찍었다. 장부의 성형품은 60개다. 사출 야간 몫 44개가 아직 마감되지 않았다
                val planned = planOrderOf(100)
                val molding = planned.molding()
                productionFixture.사이클(molding, count = 30, from = at(24, 16, 0), everySec = 60)
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 18, 1))
                productionFixture.사이클(molding, count = 22, from = at(24, 18, 10))
                val assembly = planned.assembly()
                productionFixture.사이클(assembly, count = 100, from = at(25, 7, 0), everySec = 30)

                // when & then: ASM-02-1. 성형품 기록을 기다린다는 것을 알린다
                assertThatThrownBy { productionResultFacade.recalculate(assembly.workOrderId, now = at(25, 7, 55)) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(SEMI_STOCK_SHORT)

                // then: 조립 실적은 열린 채로 남고 성형품도 완제품도 그대로다
                assertThat(productionFixture.실적들()).filteredOn { it.itemCode == "F-LH" }.extracting("producedQty", "status")
                    .containsExactly(tuple(100L, "OPEN"))
                assertThat(stockFixture.현재고(semiId)).isEqualTo(60L)
                assertThat(stockFixture.현재고(finishedId)).isNull()
                assertThat(workOrderFixture.작업지시들()).extracting("itemCode", "status").last().isEqualTo(tuple("F-LH", "RUNNING"))
            }

            @Test
            fun `이미 조립에 쓰여 창고에 없는 성형품에 불량이 늦게 오면 그 정정만 되돌리고 알린다`() {
                // given: 사출이 성형품 102개로 마감됐고 조립이 100개를 써서 2개가 남았다. 화요일 성형품의 불량 5개가 늦게 기록됐다
                val planned = planOrderOf(100)
                closeMolding(planned)
                val assembly = planned.assembly()
                productionFixture.사이클(assembly, count = 100, from = at(25, 7, 0), everySec = 30)
                productionResultFacade.recalculate(assembly.workOrderId, now = at(25, 7, 55))
                productionFixture.불량(planned.molding(), qty = 5, detectedAt = at(24, 7, 30))

                // when & then: ASM-05-1
                assertThatThrownBy { productionResultFacade.recalculate(planned.molding().workOrderId, now = at(25, 8, 10)) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(CORRECTION_EXCEEDS_STOCK)

                // then: 사출 실적과 성형품 재고는 그대로다
                assertThat(productionFixture.실적들()).filteredOn { it.itemCode == "S-LH" }.extracting("goodQty").containsExactly(102L)
                assertThat(stockFixture.현재고(semiId)).isEqualTo(2L)
                assertThat(stockFixture.이동들()).extracting("movementType").doesNotContain("ADJUSTMENT")
            }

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

    @Nested
    @DisplayName("findShortageQty - 생산오더가 양품을 몇 개 모자라게 끝났는지 계산한다")
    inner class FindShortageQty {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `작업지시가 모두 끝났는데 양품이 모자라면 모자란 수량이 나온다`() {
                // given: 필요 수량 100개에 양품 98개로 끝났다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 52, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 6, detectedAt = at(24, 7, 10))
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 7, 40))

                // when & then
                assertThat(productionResultFacade.findShortageQty(productionFixture.생산오더("S-LH"))).isEqualTo(2L)
            }

            @Test
            fun `작업일이 끝나 못 만든 것도 모자란 수량에 든다`() {
                // given: 104개를 지시했는데 40사이클(80개)만 찍고 작업일이 끝났다
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 40, from = at(24, 7, 0))
                productionResultFacade.recalculate(molding.workOrderId, now = at(25, 6, 0, 1))

                // when & then
                assertThat(productionResultFacade.findShortageQty(productionFixture.생산오더("S-LH"))).isEqualTo(20L)
            }

            @Test
            fun `남은 작업지시가 있으면 아직 모자란 것이 아니다`() {
                // given: 사흘짜리 생산오더의 첫날 작업지시만 끝났다
                val molding = planOrderOf(10000).molding()
                productionFixture.사이클(molding, count = 880, from = at(24, 7, 0))
                productionResultFacade.recalculate(molding.workOrderId, now = at(25, 6, 0, 1))

                // when & then
                assertThat(productionResultFacade.findShortageQty(productionFixture.생산오더("S-LH"))).isEqualTo(0L)
            }

            @Test
            fun `양품이 필요한 만큼이면 모자라지 않다`() {
                // given
                val molding = planOrderOf(100).molding()
                productionFixture.사이클(molding, count = 52, from = at(24, 7, 0))
                productionFixture.불량(molding, qty = 2, detectedAt = at(24, 7, 10))
                productionResultFacade.recalculate(molding.workOrderId, now = at(24, 7, 40))

                // when & then
                assertThat(productionResultFacade.findShortageQty(productionFixture.생산오더("S-LH"))).isEqualTo(0L)
            }
        }
    }

    /** 계획이 만든 작업지시들 가운데 첫 사출과 첫 조립을 가리킨다. */
    private inner class Planned {

        fun molding(): WorkOrderRef = productionFixture.작업지시("S-LH", day(24))

        fun assembly(): WorkOrderRef =
            productionFixture.작업지시("F-LH", workOrderFixture.작업지시들().first { it.itemCode == "F-LH" }.workDate)
    }

    // 화요일 사출 작업지시(104개)를 52사이클로 다 찍어 마감한다. 불량이 2개면 양품 102개가 들어오고 A사 몫으로 100개가 예약된다
    private fun closeMolding(
        planned: Planned,
        defectQty: Long = 2,
    ) {
        val molding = planned.molding()
        productionFixture.사이클(molding, count = 52, from = at(24, 7, 0))
        productionFixture.불량(molding, qty = defectQty, detectedAt = at(24, 7, 10))
        productionResultFacade.recalculate(molding.workOrderId, now = at(24, 7, 40))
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
