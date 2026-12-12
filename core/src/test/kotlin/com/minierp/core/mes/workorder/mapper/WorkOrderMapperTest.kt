package com.minierp.core.mes.workorder.mapper

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.erp.planning.domain.ProductionOrder
import com.minierp.core.erp.planning.domain.ProductionOrderStatus
import com.minierp.core.mes.workorder.fixture.WorkOrderFixture
import com.minierp.core.erp.planning.mapper.ProductionOrderMapper
import com.minierp.core.mes.production.domain.ProductionResult
import com.minierp.core.mes.production.domain.ResultStatus
import com.minierp.core.mes.production.mapper.ProductionResultMapper
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.stock.fixture.StockFixture
import com.minierp.core.mes.workorder.domain.WorkOrder
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.tuple
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.dao.DuplicateKeyException
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

/** 작업지시를 읽고 넣는 SQL 을 실제 Oracle 에서 확인한다. 금형 M-01 은 eq03 과 eq05 에 올릴 수 있다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class WorkOrderMapperTest {

    @Autowired
    lateinit var workOrderMapper: WorkOrderMapper

    @Autowired
    lateinit var productionOrderMapper: ProductionOrderMapper

    @Autowired
    lateinit var salesOrderService: SalesOrderService

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var productionResultMapper: ProductionResultMapper

    @Autowired
    lateinit var stockFixture: StockFixture

    @Autowired
    lateinit var workOrderFixture: WorkOrderFixture

    private var orderNo: String = ""
    private var productionOrderId: Long = 0
    private var eq03: Long = 0
    private var eq05: Long = 0
    private var m01: Long = 0
    private var m02: Long = 0

    @BeforeEach
    fun `생산오더 하나와 설비 둘, 금형 둘을 넣는다`() {
        val finishedId = masterFixture.완제품("F-LH")
        val semiId = masterFixture.반제품("S-LH")
        val line = NewSalesOrderLineDto(finishedId, "F-LH", 100, LocalDate.of(2026, 11, 27))
        orderNo = salesOrderService.register(NewSalesOrderDto(masterFixture.고객("A사"), null, at(20, 9), listOf(line))).orderNo
        productionOrderId = productionOrderMapper.findNextProductionOrderId()
        productionOrderMapper.insertProductionOrder(
            ProductionOrder(
                productionOrderId, "PO-20261123-$productionOrderId", stockFixture.수주_줄의_번호(orderNo), null,
                semiId, 100, 104, LocalDate.of(2026, 11, 27), ProductionOrderStatus.PLANNED,
            ),
        )
        eq03 = masterFixture.사출기("eq03")
        eq05 = masterFixture.사출기("eq05")
        m01 = masterFixture.금형("M-01", semiId)
        m02 = masterFixture.금형("M-02", semiId)
        masterFixture.금형을_올릴_수_있다(m01, eq03)
        masterFixture.금형을_올릴_수_있다(m01, eq05)
        masterFixture.금형을_올릴_수_있다(m02, eq03)
        masterFixture.근무_달력(day(23), day(30))
    }

    @Nested
    @DisplayName("findLastOnEquipment - 설비에 잡힌 마지막 작업지시를 읽는다")
    inner class FindLastOnEquipment {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `끝나는 시각이 가장 늦은 작업지시의 금형과 끝 시각을 돌려준다`() {
                // given: eq03 에 M-01 의 작업 뒤에 M-02 의 작업이 있고, eq05 에 더 늦게 끝나는 작업이 있다
                insert(workOrder(eq03, m01, 1, at(24, 6), at(24, 12)))
                insert(workOrder(eq03, m02, 2, at(24, 12), at(24, 20)))
                insert(workOrder(eq05, m01, 1, at(24, 20), at(25, 3)))

                // when
                val last = workOrderMapper.findLastOnEquipment(eq03)

                // then: 다른 설비의 것은 보지 않는다
                assertThat(last?.moldId).isEqualTo(m02)
                assertThat(last?.plannedEndAt).isEqualTo(at(24, 20))
            }

            @Test
            fun `취소된 작업지시는 보지 않는다`() {
                // given
                insert(workOrder(eq03, m01, 1, at(24, 6), at(24, 12)))
                insert(workOrder(eq03, m02, 2, at(24, 12), at(24, 20), WorkOrderStatus.CANCELLED))

                // when & then
                assertThat(workOrderMapper.findLastOnEquipment(eq03)?.moldId).isEqualTo(m01)
            }

            @Test
            fun `잡힌 작업지시가 없으면 null 을 돌려준다`() {
                // given: 작업지시가 없다

                // when & then
                assertThat(workOrderMapper.findLastOnEquipment(eq03)).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findLastEndAtByMoldId - 금형이 비는 시각을 읽는다")
    inner class FindLastEndAtByMoldId {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `어느 설비에 있든 그 금형의 가장 늦은 끝 시각을 돌려준다`() {
                // given: M-01 이 eq03 에서 12시까지, eq05 에서 그 뒤 새벽 3시까지 쓰인다
                insert(workOrder(eq03, m01, 1, at(24, 6), at(24, 12)))
                insert(workOrder(eq05, m01, 1, at(24, 20), at(25, 3)))
                insert(workOrder(eq03, m02, 2, at(25, 6), at(25, 9)))

                // when & then
                assertThat(workOrderMapper.findLastEndAtByMoldId(m01)).isEqualTo(at(25, 3))
            }

            @Test
            fun `그 금형의 작업지시가 없으면 null 을 돌려준다`() {
                // given: 작업지시가 없다

                // when & then
                assertThat(workOrderMapper.findLastEndAtByMoldId(m01)).isNull()
            }
        }
    }

    @Nested
    @DisplayName("countMoldsForProductionOrder - 금형이 그 생산오더의 품목을 만드는 금형인지 센다")
    inner class CountMoldsForProductionOrder {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그 품목을 만드는 금형이면 1, 다른 품목의 금형이면 0을 돌려준다`() {
                // given: 생산오더는 S-LH 를 만든다. M-09 는 S-RH 의 금형이다
                val m09 = masterFixture.금형("M-09", masterFixture.반제품("S-RH"))

                // when & then
                assertThat(workOrderMapper.countMoldsForProductionOrder(productionOrderId, m01)).isEqualTo(1)
                assertThat(workOrderMapper.countMoldsForProductionOrder(productionOrderId, m09)).isZero()
            }
        }
    }

    @Nested
    @DisplayName("countMoldOverlapsOnOtherEquipment - 금형이 같은 시간에 다른 설비에 잡혀 있는지 센다")
    inner class CountMoldOverlapsOnOtherEquipment {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `시간이 겹치는 다른 설비의 작업지시를 센다`() {
                // given: M-01 이 eq03 에서 06시부터 12시까지 쓰인다
                insert(workOrder(eq03, m01, 1, at(24, 6), at(24, 12)))

                // when & then: eq05 에서 10시부터 쓰려 하면 겹친다
                assertThat(workOrderMapper.countMoldOverlapsOnOtherEquipment(m01, eq05, at(24, 10), at(24, 15))).isEqualTo(1)
            }

            @Test
            fun `앞의 작업이 끝나는 시각에 시작하면 겹치지 않는다`() {
                // given
                insert(workOrder(eq03, m01, 1, at(24, 6), at(24, 12)))

                // when & then: 12시에 풀린 금형을 12시부터 쓴다
                assertThat(workOrderMapper.countMoldOverlapsOnOtherEquipment(m01, eq05, at(24, 12), at(24, 15))).isZero()
            }

            @Test
            fun `같은 설비의 작업과 다른 금형의 작업과 취소된 작업은 세지 않는다`() {
                // given
                insert(workOrder(eq05, m01, 1, at(24, 6), at(24, 12)))
                insert(workOrder(eq03, m02, 1, at(24, 6), at(24, 12)))
                insert(workOrder(eq03, m01, 2, at(24, 12), at(24, 20), WorkOrderStatus.CANCELLED))

                // when & then
                assertThat(workOrderMapper.countMoldOverlapsOnOtherEquipment(m01, eq05, at(24, 10), at(24, 15))).isZero()
            }
        }
    }

    @Nested
    @DisplayName("findByIdForUpdate - 작업지시 하나를 잠그고 읽는다")
    inner class FindByIdForUpdate {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `있는 작업지시를 그대로 돌려준다`() {
                // given
                val workOrder = workOrder(eq03, m01, 1, at(24, 6), at(24, 12))
                insert(workOrder)

                // when & then
                assertThat(workOrderMapper.findByIdForUpdate(workOrder.workOrderId)).isEqualTo(workOrder)
            }

            @Test
            fun `없는 번호면 null 을 돌려준다`() {
                // given: 작업지시가 없다

                // when & then
                assertThat(workOrderMapper.findByIdForUpdate(999_999_999)).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findStatusById - 작업지시 하나의 상태를 잠그지 않고 읽는다")
    inner class FindStatusById {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `작업지시의 상태를 돌려준다`() {
                // given
                val workOrder = workOrder(eq03, m01, 1, at(24, 6), at(24, 12), status = WorkOrderStatus.CLOSED)
                insert(workOrder)

                // when & then
                assertThat(workOrderMapper.findStatusById(workOrder.workOrderId)).isEqualTo(WorkOrderStatus.CLOSED)
            }

            @Test
            fun `없는 번호면 null 을 돌려준다`() {
                // given: 작업지시가 없다

                // when & then
                assertThat(workOrderMapper.findStatusById(999_999_999)).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findActiveIdsUntil - 설비에 내려갔거나 도는 중이고 작업일이 그날까지인 작업지시를 읽는다")
    inner class FindActiveIdsUntil {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `끝났거나 취소된 것과 작업일이 그 뒤인 것은 빼고 시작하는 시각의 순서로 돌려준다`() {
                // given
                val later = workOrder(eq03, m01, 2, at(24, 12), at(24, 15))
                val earlier = workOrder(eq03, m01, 1, at(24, 6), at(24, 12), WorkOrderStatus.RUNNING)
                val closed = workOrder(eq05, m01, 1, at(24, 15), at(24, 18), WorkOrderStatus.CLOSED)
                val cancelled = workOrder(eq05, m01, 2, at(24, 18), at(24, 20), WorkOrderStatus.CANCELLED)
                val tomorrow = workOrder(eq03, m01, 1, at(25, 6), at(25, 9), workDate = day(25))
                listOf(later, earlier, closed, cancelled, tomorrow).forEach { insert(it) }

                // when & then
                assertThat(workOrderMapper.findActiveIdsUntil(day(24))).containsExactly(earlier.workOrderId, later.workOrderId)
                assertThat(workOrderMapper.findActiveIdsUntil(day(25))).containsExactly(earlier.workOrderId, later.workOrderId, tomorrow.workOrderId)
            }
        }
    }

    @Nested
    @DisplayName("findProgressByWorkDate - 작업일 하나의 작업지시와 그 실적의 합을 읽는다")
    inner class FindProgressByWorkDate {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그 작업일의 작업지시를 설비 코드와 시작의 순서로 교대별 실적을 더해 돌려준다`() {
                // given: 11-24 에 eq05 의 것 하나, eq03 의 것 둘(12시 것이 주간 10번, 야간 5번 찍음). 11-25 의 것 하나
                val (dayShift, nightShift) = masterFixture.교대()
                val eq05First = workOrder(eq05, m01, 1, at(24, 6), at(24, 12))
                val eq03Second = workOrder(eq03, m02, 2, at(24, 12), at(24, 18), WorkOrderStatus.RUNNING)
                val eq03First = workOrder(eq03, m02, 1, at(24, 6), at(24, 12), WorkOrderStatus.CLOSED)
                val tomorrow = workOrder(eq03, m02, 3, at(25, 6), at(25, 9), workDate = day(25))
                listOf(eq05First, eq03Second, eq03First, tomorrow).forEach { insert(it) }
                result(eq03Second.workOrderId, dayShift, cycleCount = 10)
                result(eq03Second.workOrderId, nightShift, cycleCount = 5)

                // when
                val rows = workOrderMapper.findProgressByWorkDate(day(24), null)

                // then: 실적이 없는 작업지시는 0 이다
                assertThat(rows)
                    .extracting("workOrderNo", "equipmentCode", "moldCode", "itemCode", "status", "cycleCount", "producedQty", "goodQty")
                    .containsExactly(
                        tuple(eq03First.workOrderNo, "eq03", "M-02", "S-LH", WorkOrderStatus.CLOSED, 0L, 0L, 0L),
                        tuple(eq03Second.workOrderNo, "eq03", "M-02", "S-LH", WorkOrderStatus.RUNNING, 15L, 30L, 30L),
                        tuple(eq05First.workOrderNo, "eq05", "M-01", "S-LH", WorkOrderStatus.RELEASED, 0L, 0L, 0L),
                    )
            }

            @Test
            fun `설비를 주면 그 설비의 것만 돌려준다`() {
                // given
                val eq05First = workOrder(eq05, m01, 1, at(24, 6), at(24, 12))
                listOf(eq05First, workOrder(eq03, m02, 1, at(24, 6), at(24, 12))).forEach { insert(it) }

                // when & then
                assertThat(workOrderMapper.findProgressByWorkDate(day(24), eq05).map { it.workOrderNo })
                    .containsExactly(eq05First.workOrderNo)
            }
        }
    }

    @Nested
    @DisplayName("findCurrentProgress - 설비마다 지금의 작업지시와 그 실적의 합을 읽는다")
    inner class FindCurrentProgress {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `도는 작업지시가 있으면 먼저 내려간 것보다 그것을 고르고 교대별 실적을 더한다`() {
                // given: SCR-07. eq03 은 06시의 것을 건너뛰고 12시의 것이 돈다. 주간에 10번(20개), 야간에 5번(10개)을 찍었다
                val (dayShift, nightShift) = masterFixture.교대()
                val released = workOrder(eq03, m01, 1, at(24, 6), at(24, 12))
                val running = workOrder(eq03, m01, 2, at(24, 12), at(24, 18), WorkOrderStatus.RUNNING)
                listOf(released, running).forEach { insert(it) }
                result(running.workOrderId, dayShift, cycleCount = 10)
                result(running.workOrderId, nightShift, cycleCount = 5)

                // when & then: eq05 는 작업지시가 없어 오지 않는다
                assertThat(workOrderMapper.findCurrentProgress(day(24)))
                    .extracting("equipmentId", "workOrderNo", "status", "itemCode", "plannedQty", "producedQty", "cycleCount")
                    .containsExactly(tuple(eq03, running.workOrderNo, WorkOrderStatus.RUNNING, "S-LH", 100L, 30L, 15L))
            }

            @Test
            fun `도는 것이 없으면 그 작업일에 내려간 것 가운데 가장 이른 것을 실적 0 으로 고른다`() {
                // given: SCR-07-1. eq03 의 06시 것은 끝났고 다음 것은 아직 셋업 중이다
                val closed = workOrder(eq03, m01, 1, at(24, 6), at(24, 12), WorkOrderStatus.CLOSED)
                val next = workOrder(eq03, m01, 2, at(24, 12), at(24, 15), plannedQty = 800)
                val later = workOrder(eq03, m01, 3, at(24, 15), at(24, 18))
                listOf(later, closed, next).forEach { insert(it) }

                // when & then
                assertThat(workOrderMapper.findCurrentProgress(day(24)))
                    .extracting("equipmentId", "workOrderNo", "status", "plannedQty", "producedQty", "cycleCount")
                    .containsExactly(tuple(eq03, next.workOrderNo, WorkOrderStatus.RELEASED, 800L, 0L, 0L))
            }

            @Test
            fun `다른 작업일에 내려간 것과 끝났거나 취소된 것은 고르지 않는다`() {
                // given: SCR-07-2, SCR-07-3
                val tomorrow = workOrder(eq03, m01, 1, at(25, 6), at(25, 9), workDate = day(25))
                val closed = workOrder(eq05, m01, 1, at(24, 6), at(24, 12), WorkOrderStatus.CLOSED)
                val cancelled = workOrder(eq05, m01, 2, at(24, 12), at(24, 15), WorkOrderStatus.CANCELLED)
                listOf(tomorrow, closed, cancelled).forEach { insert(it) }

                // when & then
                assertThat(workOrderMapper.findCurrentProgress(day(24))).isEmpty()
                assertThat(workOrderMapper.findCurrentProgress(day(25))).extracting("workOrderNo").containsExactly(tomorrow.workOrderNo)
            }

            @Test
            fun `도는 작업지시는 작업일이 지났어도 고른다`() {
                // given: 06시에 작업일이 넘어갔지만 아직 마감되지 않아 도는 중이다
                val running = workOrder(eq03, m01, 1, at(24, 18), at(25, 5), WorkOrderStatus.RUNNING)
                insert(running)

                // when & then
                assertThat(workOrderMapper.findCurrentProgress(day(25))).extracting("workOrderNo").containsExactly(running.workOrderNo)
            }

            @Test
            fun `도는 작업지시가 둘이면 늦게 시작한 것을 고른다`() {
                // given: SCR-07-4. 어제 것은 마감을 기다리며 도는 중으로 남았고 오늘 것이 돈다
                val yesterday = workOrder(eq03, m01, 1, at(24, 18), at(25, 5), WorkOrderStatus.RUNNING)
                val today = workOrder(eq03, m01, 1, at(25, 6), at(25, 12), WorkOrderStatus.RUNNING, workDate = day(25))
                listOf(today, yesterday).forEach { insert(it) }

                // when & then
                assertThat(workOrderMapper.findCurrentProgress(day(25))).extracting("workOrderNo").containsExactly(today.workOrderNo)
            }
        }
    }

    @Nested
    @DisplayName("findUnfinished - 설비에 거는 끝나지 않은 작업지시를 읽는다")
    inner class FindUnfinished {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `끝났거나 취소된 것은 빼고 금형과 품목의 코드, 수주 줄을 붙여 시작하는 시각의 순서로 돌려준다`() {
                // given: 작업일과 관계없이 끝나지 않았으면 담는다
                val later = workOrder(eq03, m01, 2, at(24, 12), at(24, 15))
                val earlier = workOrder(eq03, m02, 1, at(24, 6), at(24, 12), WorkOrderStatus.RUNNING)
                val closed = workOrder(eq05, m01, 1, at(24, 15), at(24, 18), WorkOrderStatus.CLOSED)
                val cancelled = workOrder(eq05, m01, 2, at(24, 18), at(24, 20), WorkOrderStatus.CANCELLED)
                val tomorrow = workOrder(eq05, m01, 1, at(25, 6), at(25, 9), workDate = day(25), plannedQty = 300)
                listOf(later, earlier, closed, cancelled, tomorrow).forEach { insert(it) }

                // when
                val unfinished = workOrderMapper.findUnfinished()

                // then: 사출의 작업지시도 생산오더를 거쳐 그 수주 줄에 닿는다
                assertThat(unfinished)
                    .extracting("equipmentId", "workOrderNo", "moldCode", "itemCode", "plannedQty", "plannedStartAt", "plannedEndAt", "orderNo", "lineNo")
                    .containsExactly(
                        tuple(eq03, earlier.workOrderNo, "M-02", "S-LH", 100L, at(24, 6), at(24, 12), orderNo, 1L),
                        tuple(eq03, later.workOrderNo, "M-01", "S-LH", 100L, at(24, 12), at(24, 15), orderNo, 1L),
                        tuple(eq05, tomorrow.workOrderNo, "M-01", "S-LH", 300L, at(25, 6), at(25, 9), orderNo, 1L),
                    )
            }

            @Test
            fun `끝나지 않은 작업지시가 없으면 빈 목록을 돌려준다`() {
                // given: 작업지시가 없다

                // when & then
                assertThat(workOrderMapper.findUnfinished()).isEmpty()
            }
        }
    }

    @Nested
    @DisplayName("updateStatus - 작업지시의 상태를 바꾼다")
    inner class UpdateStatus {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `지금 상태가 맞으면 바꾸고 1을 돌려준다`() {
                // given
                val workOrder = workOrder(eq03, m01, 1, at(24, 6), at(24, 12))
                insert(workOrder)

                // when
                val updated = workOrderMapper.updateStatus(workOrder.workOrderId, WorkOrderStatus.RELEASED, WorkOrderStatus.RUNNING)

                // then
                assertThat(updated).isEqualTo(1)
                assertThat(workOrderMapper.findByIdForUpdate(workOrder.workOrderId)?.status).isEqualTo(WorkOrderStatus.RUNNING)
            }

            @Test
            fun `지금 상태가 다르면 바꾸지 않고 0을 돌려준다`() {
                // given: 이미 도는 중이다
                val workOrder = workOrder(eq03, m01, 1, at(24, 6), at(24, 12), WorkOrderStatus.RUNNING)
                insert(workOrder)

                // when & then
                assertThat(workOrderMapper.updateStatus(workOrder.workOrderId, WorkOrderStatus.RELEASED, WorkOrderStatus.CLOSED)).isZero()
                assertThat(workOrderMapper.findByIdForUpdate(workOrder.workOrderId)?.status).isEqualTo(WorkOrderStatus.RUNNING)
            }
        }
    }

    @Nested
    @DisplayName("countOpenByProductionOrder - 생산오더의 작업지시 가운데 끝나지 않은 것을 센다")
    inner class CountOpenByProductionOrder {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `설비에 내려갔거나 도는 중인 것만 센다`() {
                // given: 같은 생산오더에 내려감, 도는 중, 끝남이 하나씩이다
                insert(workOrder(eq03, m01, 1, at(24, 6), at(24, 12)))
                insert(workOrder(eq03, m01, 2, at(24, 12), at(24, 18), WorkOrderStatus.RUNNING))
                insert(workOrder(eq03, m01, 3, at(24, 18), at(24, 23), WorkOrderStatus.CLOSED))

                // when & then
                assertThat(workOrderMapper.countOpenByProductionOrder(productionOrderId)).isEqualTo(2L)
            }
        }
    }

    @Nested
    @DisplayName("findMaxSeqNo - 그 설비의 그 작업일에 매긴 가장 큰 순번을 읽는다")
    inner class FindMaxSeqNo {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그 설비와 그 작업일의 것만 본다`() {
                // given
                insert(workOrder(eq03, m01, 1, at(24, 6), at(24, 12)))
                insert(workOrder(eq03, m02, 2, at(24, 12), at(24, 20)))
                insert(workOrder(eq05, m01, 5, at(24, 20), at(25, 3)))

                // when & then
                assertThat(workOrderMapper.findMaxSeqNo(eq03, day(24))).isEqualTo(2)
                assertThat(workOrderMapper.findMaxSeqNo(eq03, day(25))).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findNextWorkOrderIds - 작업지시의 번호를 필요한 만큼 받는다")
    inner class FindNextWorkOrderIds {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `요청한 수만큼 서로 다른 번호를 받고 다시 부르면 더 큰 번호를 받는다`() {
                // given: 따로 준비할 것이 없다

                // when: 사흘짜리 작업의 번호 셋을 받고, 이어서 조립의 번호 셋을 받는다
                val first = workOrderMapper.findNextWorkOrderIds(3)
                val second = workOrderMapper.findNextWorkOrderIds(3)

                // then
                assertThat(first).hasSize(3).doesNotHaveDuplicates()
                assertThat(second.min()).isGreaterThan(first.max())
            }
        }
    }

    @Nested
    @DisplayName("insertWorkOrders - 작업지시 여러 개를 문장 하나로 넣는다")
    inner class InsertWorkOrders {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `넣은 작업지시를 읽으면 같은 내용이다`() {
                // given: 화요일과 수요일로 나뉜 작업
                val workOrders = listOf(
                    workOrder(eq03, m01, 1, at(24, 6), at(25, 6), workDate = day(24), plannedQty = 3680),
                    workOrder(eq03, m01, 1, at(25, 6), at(25, 9), workDate = day(25), plannedQty = 480),
                )

                // when
                workOrderMapper.insertWorkOrders(workOrders)

                // then
                assertThat(workOrderFixture.작업지시들())
                    .extracting("itemCode", "equipmentCode", "moldCode", "workDate", "seqNo", "plannedQty", "plannedStartAt", "plannedEndAt", "status")
                    .containsExactly(
                        tuple("S-LH", "eq03", "M-01", day(24), 1L, 3680L, at(24, 6), at(25, 6), "RELEASED"),
                        tuple("S-LH", "eq03", "M-01", day(25), 1L, 480L, at(25, 6), at(25, 9), "RELEASED"),
                    )
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `한 설비의 한 작업일에 같은 순번을 두 번 넣으면 유일 제약에 걸린다`() {
                // given
                insert(workOrder(eq03, m01, 1, at(24, 6), at(24, 12)))

                // when & then
                assertThatThrownBy { insert(workOrder(eq03, m02, 1, at(24, 12), at(24, 20))) }
                    .isInstanceOf(DuplicateKeyException::class.java)
            }

            @Test
            fun `올릴 수 없는 금형과 설비의 조합이면 외래 키에 걸린다`() {
                // given: M-02 는 eq05 에 올릴 수 없다

                // when & then
                assertThatThrownBy { insert(workOrder(eq05, m02, 1, at(24, 6), at(24, 12))) }
                    .isInstanceOf(DataIntegrityViolationException::class.java)
            }
        }
    }

    @Nested
    @DisplayName("findSummaries, countWorkOrders - 작업지시 목록의 한 쪽과 전체 수를 읽는다")
    inner class FindSummaries {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `시작이 늦은 것부터 설비, 금형, 품목의 코드와 함께 쪽을 나눠 읽는다`() {
                // given: eq03 에 24일, eq05 에 25일, eq03 에 26일. M-02 는 eq03 에만 올릴 수 있다
                val first = workOrder(eq03, m01, 1, at(24, 6), at(24, 12))
                val second = workOrder(eq05, m01, 1, at(25, 6), at(25, 12), workDate = day(25))
                val third = workOrder(eq03, m02, 1, at(26, 6), at(26, 12), workDate = day(26))
                listOf(first, second, third).forEach(::insert)

                // when
                val firstPage = workOrderMapper.findSummaries(0, 2)
                val secondPage = workOrderMapper.findSummaries(2, 2)

                // then
                assertThat(firstPage).extracting("workOrderNo", "equipmentCode", "moldCode", "itemCode")
                    .containsExactly(
                        tuple(third.workOrderNo, "eq03", "M-02", "S-LH"),
                        tuple(second.workOrderNo, "eq05", "M-01", "S-LH"),
                    )
                assertThat(secondPage.map { it.workOrderNo }).containsExactly(first.workOrderNo)
                assertThat(workOrderMapper.countWorkOrders()).isEqualTo(3)
            }
        }
    }

    @Nested
    @DisplayName("findIdByWorkOrderNoAndEquipmentId - 설비에 잡힌 작업지시의 줄 번호를 번호로 읽는다")
    inner class FindIdByWorkOrderNoAndEquipmentId {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그 설비에 잡힌 번호면 그 작업지시의 줄 번호를 돌려준다`() {
                // given
                val first = workOrder(eq03, m01, 1, at(24, 6), at(24, 12))
                val second = workOrder(eq03, m01, 2, at(24, 12), at(24, 18))
                listOf(first, second).forEach(::insert)

                // when & then
                assertThat(workOrderMapper.findIdByWorkOrderNoAndEquipmentId(second.workOrderNo, eq03)).isEqualTo(second.workOrderId)
            }

            @Test
            fun `번호가 있어도 다른 설비에 잡혀 있으면 null 을 돌려준다`() {
                // given
                val onEq03 = workOrder(eq03, m01, 1, at(24, 6), at(24, 12))
                insert(onEq03)

                // when & then
                assertThat(workOrderMapper.findIdByWorkOrderNoAndEquipmentId(onEq03.workOrderNo, eq05)).isNull()
            }

            @Test
            fun `없으면 null 을 돌려준다`() {
                // given: 작업지시가 없다

                // when & then
                assertThat(workOrderMapper.findIdByWorkOrderNoAndEquipmentId("WO-99", eq03)).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findKeyByWorkOrderNo - 작업지시 번호로 줄 번호와 작업일을 읽는다")
    inner class FindKeyByWorkOrderNo {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `번호가 있으면 그 작업지시의 줄 번호와 작업일을 돌려준다`() {
                // given
                val onDay25 = workOrder(eq03, m01, 1, at(25, 6), at(25, 18), workDate = day(25))
                insert(onDay25)

                // when
                val key = workOrderMapper.findKeyByWorkOrderNo(onDay25.workOrderNo)

                // then
                assertThat(key?.workOrderId).isEqualTo(onDay25.workOrderId)
                assertThat(key?.workDate).isEqualTo(day(25))
            }

            @Test
            fun `없으면 null 을 돌려준다`() {
                // given: 작업지시가 없다

                // when & then
                assertThat(workOrderMapper.findKeyByWorkOrderNo("WO-99")).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findLastOfUnfinishedProductionOrders - 끝나지 않은 생산오더마다 마지막 작업지시를 읽는다")
    inner class FindLastOfUnfinishedProductionOrders {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `가장 늦게 끝나는 작업지시를 수주 줄, 필요 수량, 금형의 칸 수와 수율, 그 설비의 사이클과 함께 읽는다`() {
                // given: 11-24 에 둘을 잡았다
                insert(workOrder(eq03, m01, 1, at(24, 6), at(24, 12)))
                val last = workOrder(eq03, m01, 2, at(24, 12), at(24, 18), plannedQty = 104)
                insert(last)

                // when
                val found = workOrderMapper.findLastOfUnfinishedProductionOrders(day(25))

                // then
                assertThat(found)
                    .extracting(
                        "productionOrderId", "orderNo", "lineNo", "requiredQty", "workOrderId", "equipmentId", "moldId", "workDate", "status",
                        "plannedQty", "plannedStartAt", "plannedEndAt", "cavityCount", "expectedYield", "stdCycleTimeSec",
                    )
                    .containsExactly(
                        tuple(
                            productionOrderId, orderNo, 1L, 100L, last.workOrderId, eq03, m01, day(24), WorkOrderStatus.RELEASED,
                            104L, at(24, 12), at(24, 18), 2L, BigDecimal("0.98"), BigDecimal("45"),
                        ),
                    )
            }

            @Test
            fun `취소된 작업지시는 마지막으로 보지 않는다`() {
                // given
                val first = workOrder(eq03, m01, 1, at(24, 6), at(24, 12), status = WorkOrderStatus.CLOSED)
                insert(first)
                insert(workOrder(eq03, m01, 2, at(24, 12), at(24, 18), status = WorkOrderStatus.CANCELLED))

                // when & then
                assertThat(workOrderMapper.findLastOfUnfinishedProductionOrders(day(25))).extracting("workOrderId")
                    .containsExactly(first.workOrderId)
            }

            @Test
            fun `기준 작업일과 그 뒤에 작업지시가 있으면 읽지 않는다`() {
                // given: 며칠짜리 생산오더의 마지막 날이 11-25 다
                insert(workOrder(eq03, m01, 1, at(24, 6), at(24, 12)))
                insert(workOrder(eq03, m01, 1, at(25, 6), at(25, 12), workDate = day(25)))

                // when & then
                assertThat(workOrderMapper.findLastOfUnfinishedProductionOrders(day(25))).isEmpty()
            }

            @Test
            fun `끝난 생산오더는 읽지 않는다`() {
                // given
                insert(workOrder(eq03, m01, 1, at(24, 6), at(24, 12), status = WorkOrderStatus.CLOSED))
                productionOrderMapper.updateStatus(productionOrderId, ProductionOrderStatus.PLANNED, ProductionOrderStatus.COMPLETED)

                // when & then
                assertThat(workOrderMapper.findLastOfUnfinishedProductionOrders(day(25))).isEmpty()
            }
        }
    }

    @Nested
    @DisplayName("findReleasedOnEquipmentFrom - 설비에 그 작업일부터 잡혀 있는 작업지시를 읽는다")
    inner class FindReleasedOnEquipmentFrom {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그 설비의 그 작업일 이후에 내려간 것만 시작하는 시각의 순서로 금형의 칸 수와 사이클과 함께 읽는다`() {
                // given: 앞의 작업일, 다른 설비, 취소된 것은 빠진다
                insert(workOrder(eq03, m01, 1, at(24, 6), at(24, 12)))
                val second = workOrder(eq03, m02, 2, at(25, 12), at(25, 18), workDate = day(25))
                val first = workOrder(eq03, m01, 1, at(25, 6), at(25, 12), workDate = day(25), plannedQty = 200)
                insert(second)
                insert(first)
                insert(workOrder(eq03, m02, 1, at(26, 6), at(26, 12), status = WorkOrderStatus.CANCELLED, workDate = day(26)))
                insert(workOrder(eq05, m01, 1, at(26, 6), at(26, 12), workDate = day(26)))

                // when
                val found = workOrderMapper.findReleasedOnEquipmentFrom(eq03, day(25))

                // then
                assertThat(found).extracting("productionOrderId", "moldId", "plannedQty", "plannedStartAt", "cavityCount", "stdCycleTimeSec")
                    .containsExactly(
                        tuple(productionOrderId, m01, 200L, at(25, 6), 2L, BigDecimal("45")),
                        tuple(productionOrderId, m02, 100L, at(25, 12), 2L, BigDecimal("45")),
                    )
            }
        }
    }

    @Nested
    @DisplayName("updateCancelledOnEquipmentFrom - 설비에 그 작업일부터 잡혀 있는 작업지시를 취소한다")
    inner class UpdateCancelledOnEquipmentFrom {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그 설비의 그 작업일 이후에 내려간 것만 취소하고 취소한 수를 돌려준다`() {
                // given
                val before = workOrder(eq03, m01, 1, at(24, 6), at(24, 12))
                val target = workOrder(eq03, m01, 1, at(25, 6), at(25, 12), workDate = day(25))
                val otherEquipment = workOrder(eq05, m01, 1, at(26, 6), at(26, 12), workDate = day(26))
                listOf(before, target, otherEquipment).forEach(::insert)

                // when
                val cancelledCount = workOrderMapper.updateCancelledOnEquipmentFrom(eq03, day(25))

                // then
                assertThat(cancelledCount).isEqualTo(1)
                assertThat(workOrderFixture.작업지시들()).extracting("workOrderNo", "status")
                    .containsExactly(
                        tuple(before.workOrderNo, "RELEASED"),
                        tuple(target.workOrderNo, "CANCELLED"),
                        tuple(otherEquipment.workOrderNo, "RELEASED"),
                    )
            }
        }
    }

    private fun insert(workOrder: WorkOrder) = workOrderMapper.insertWorkOrders(listOf(workOrder))

    // 금형 M-01 은 한 번에 둘을 찍는다
    private fun result(
        workOrderId: Long,
        shiftId: Long,
        cycleCount: Long,
    ) = productionResultMapper.mergeProductionResult(
        ProductionResult(workOrderId, shiftId, cycleCount, cycleCount * 2, 0, cycleCount * 2, ResultStatus.OPEN, null),
    )

    private fun workOrder(
        equipmentId: Long,
        moldId: Long,
        seqNo: Long,
        startAt: LocalDateTime,
        endAt: LocalDateTime,
        status: WorkOrderStatus = WorkOrderStatus.RELEASED,
        workDate: LocalDate = day(24),
        plannedQty: Long = 100,
    ): WorkOrder {
        val id = workOrderMapper.findNextWorkOrderIds(1).single()
        return WorkOrder(id, "WO-20261124-$id", productionOrderId, equipmentId, moldId, workDate, seqNo, plannedQty, startAt, endAt, status)
    }

    companion object {
        private fun day(dayOfMonth: Int): LocalDate = LocalDate.of(2026, 11, dayOfMonth)

        private fun at(
            dayOfMonth: Int,
            hour: Int,
        ): LocalDateTime = LocalDateTime.of(2026, 11, dayOfMonth, hour, 0)
    }
}
