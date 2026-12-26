package com.minierp.core.mes.workorder.mapper

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.dto.internal.NeighborWorkDto
import com.minierp.core.mes.workorder.dto.internal.PrecedingWorkDto
import com.minierp.core.mes.workorder.dto.internal.WaitingAssemblyDto
import com.minierp.core.mes.workorder.fixture.WorkOrderChangeRefs
import com.minierp.core.mes.workorder.fixture.WorkOrderChangeSeed
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

/** 작업지시를 옮길 때 읽는 SQL 을 실제 Oracle 에서 확인한다. 준비 데이터는 테스트의 트랜잭션 안에서 넣어 되돌린다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class WorkOrderChangeMapperTest {

    @Autowired
    lateinit var workOrderChangeMapper: WorkOrderChangeMapper

    @Autowired
    lateinit var workOrderMapper: WorkOrderMapper

    @Autowired
    lateinit var changeSeed: WorkOrderChangeSeed

    lateinit var refs: WorkOrderChangeRefs

    @BeforeEach
    fun `고장 난 설비의 작업지시를 넣는다`() {
        refs = changeSeed.고장_난_설비의_작업지시()
    }

    @Nested
    @DisplayName("findChangeTarget - 옮길 작업지시와 그 수주 줄을 읽는다")
    inner class FindChangeTarget {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `사출 작업지시는 자리와 금형의 칸 수와 그 조립 생산오더와 수주 줄의 납기를 함께 읽는다`() {
                // given: @BeforeEach 의 사출 B

                // when
                val target = checkNotNull(workOrderChangeMapper.findChangeTarget(refs.b))

                // then
                assertThat(target.workOrderNo).isEqualTo(refs.b)
                assertThat(target.status).isEqualTo(WorkOrderStatus.RELEASED)
                assertThat(target.equipmentCode).isEqualTo("eq03")
                assertThat(target.moldId).isEqualTo(refs.moldId)
                assertThat(target.moldCode).isEqualTo("M-01")
                assertThat(target.cavityCount).isEqualTo(2)
                assertThat(target.workDate).isEqualTo(DAY)
                assertThat(target.plannedQty).isEqualTo(600)
                assertThat(target.plannedStartAt).isEqualTo(DAY.atTime(8, 0))
                assertThat(target.plannedEndAt).isEqualTo(DAY.atTime(11, 20))
                assertThat(target.productionOrderId).isEqualTo(refs.moldingOrderId)
                assertThat(target.parentProductionOrderId).isNotNull()
                assertThat(target.orderNo).isEqualTo(refs.orderNo)
                assertThat(target.lineNo).isEqualTo(1)
                assertThat(target.dueDate).isEqualTo(LocalDate.of(2026, 11, 27))
            }

            @Test
            fun `조립 작업지시는 위의 생산오더가 비어 있다`() {
                // given: @BeforeEach 의 조립 D

                // when
                val target = checkNotNull(workOrderChangeMapper.findChangeTarget(refs.d))

                // then
                assertThat(target.parentProductionOrderId).isNull()
                assertThat(target.equipmentCode).isEqualTo("as01")
            }

            @Test
            fun `없는 작업지시 번호는 null 이다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertThat(workOrderChangeMapper.findChangeTarget("WO-NOPE")).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findDestination - 옮겨 갈 설비와 그 설비에서의 금형의 사이클 타임을 읽는다")
    inner class FindDestination {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `금형을 올릴 수 있는 설비면 표준 사이클 타임을 함께 읽는다`() {
                // given: M-01 은 eq05 에서 50초다

                // when
                val destination = checkNotNull(workOrderChangeMapper.findDestination("eq05", refs.moldId))

                // then
                assertThat(destination.equipmentCode).isEqualTo("eq05")
                assertThat(destination.stdCycleTimeSec).isEqualByComparingTo(BigDecimal("50"))
            }

            @Test
            fun `금형을 올릴 수 없는 설비면 사이클 타임이 비어 있고 없는 설비면 null 이다`() {
                // given: as01 에는 M-01 을 올릴 수 없다

                // when
                val noMold = checkNotNull(workOrderChangeMapper.findDestination("as01", refs.moldId))
                val noEquipment = workOrderChangeMapper.findDestination("eq99", refs.moldId)

                // then
                assertThat(noMold.stdCycleTimeSec).isNull()
                assertThat(noEquipment).isNull()
            }
        }
    }

    @Nested
    @DisplayName("countWorkingDay, findNextWorkingDay - 근무 달력을 본다")
    inner class WorkingDay {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `쉬지 않는 날만 근무일이고 다음 근무일은 쉬는 날과 달력에 없는 날을 건너뛴다`() {
                // given: 근무 달력은 11-23 ~ 11-30 이고 11-28, 11-29 는 주말이다

                // when & then
                assertThat(workOrderChangeMapper.countWorkingDay(DAY)).isEqualTo(1)
                assertThat(workOrderChangeMapper.countWorkingDay(LocalDate.of(2026, 11, 28))).isZero()
                assertThat(workOrderChangeMapper.countWorkingDay(LocalDate.of(2026, 12, 1))).isZero()
                assertThat(workOrderChangeMapper.findNextWorkingDay(LocalDate.of(2026, 11, 27))).isEqualTo(LocalDate.of(2026, 11, 30))
                assertThat(workOrderChangeMapper.findNextWorkingDay(LocalDate.of(2026, 11, 30))).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findPrecedingWork - 옮겨 갈 설비에서 그 작업일까지의 마지막 작업지시를 읽는다")
    inner class FindPrecedingWork {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그날의 마지막 작업이 있으면 그것이고 없으면 앞 작업일의 마지막 작업이다`() {
                // given: eq05 에는 11-24 에 C 가 19:00 까지 있다
                val eq05 = checkNotNull(workOrderChangeMapper.findDestination("eq05", refs.moldId)).equipmentId
                // C 는 600개를 지시했고 아직 만든 것이 없다. M-01 은 칸 2개, eq05 에서 50초다
                val expected = PrecedingWorkDto(refs.moldId, DAY, DAY.atTime(19, 0), WorkOrderStatus.RELEASED, 600, 2, BigDecimal("50"))

                // when & then: 사이클 타임은 자릿수가 아니라 값으로 견준다
                listOf(DAY, DAY.plusDays(1)).forEach { workDate ->
                    assertThat(workOrderChangeMapper.findPrecedingWork(eq05, workDate, NONE))
                        .usingRecursiveComparison()
                        .withComparatorForType(BigDecimal::compareTo, BigDecimal::class.java)
                        .isEqualTo(expected)
                }
                assertThat(workOrderChangeMapper.findPrecedingWork(eq05, DAY.minusDays(1), NONE)).isNull()
            }

            @Test
            fun `남은 수량은 지시 수량에서 모든 교대에 만든 수량을 뺀 것이다`() {
                // given: C 가 돌며 20사이클(40개)을 찍었다
                changeSeed.진행_중으로_바꾼다(refs.c)
                changeSeed.실적을_넣는다(refs.c, cycleCount = 20)

                // when
                val preceding = checkNotNull(workOrderChangeMapper.findPrecedingWork(refs.eq05, DAY, NONE))

                // then
                assertThat(preceding.status).isEqualTo(WorkOrderStatus.RUNNING)
                assertThat(preceding.remainingQty).isEqualTo(560)
            }

            @Test
            fun `옮길 작업지시 자신과 취소된 작업지시는 빼고 본다`() {
                // given: eq03 에는 B 뿐이다. 11-24 의 다른 작업은 취소됐다
                val bId = checkNotNull(workOrderMapper.findKeyByWorkOrderNo(refs.b)).workOrderId
                val cancelled = changeSeed.사출_작업지시를_더한다(refs, refs.eq03, DAY.atTime(12, 0), DAY.atTime(14, 0))
                workOrderMapper.updateStatus(idOf(cancelled), WorkOrderStatus.RELEASED, WorkOrderStatus.CANCELLED)

                // when & then
                assertThat(workOrderChangeMapper.findPrecedingWork(refs.eq03, DAY, bId)).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findRunningWork - 옮겨 갈 설비에서 그 작업일에 돌고 있는 작업지시를 읽는다")
    inner class FindRunningWork {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그 작업일에 돌고 있는 작업을 남은 수량과 함께 읽고 없으면 null 이다`() {
                // given: eq05 의 C 가 20사이클(40개)을 찍으며 돌고, 그 뒤에 G 가 기다린다
                changeSeed.진행_중으로_바꾼다(refs.c)
                changeSeed.실적을_넣는다(refs.c, cycleCount = 20)
                changeSeed.사출_작업지시를_더한다(refs, refs.eq05, DAY.atTime(19, 0), DAY.atTime(21, 0))
                val expected = PrecedingWorkDto(refs.moldId, DAY, DAY.atTime(19, 0), WorkOrderStatus.RUNNING, 560, 2, BigDecimal("50"))

                // when & then
                assertThat(workOrderChangeMapper.findRunningWork(refs.eq05, DAY))
                    .usingRecursiveComparison()
                    .withComparatorForType(BigDecimal::compareTo, BigDecimal::class.java)
                    .isEqualTo(expected)
                assertThat(workOrderChangeMapper.findRunningWork(refs.eq05, DAY.plusDays(1))).isNull()
                assertThat(workOrderChangeMapper.findRunningWork(refs.eq03, DAY)).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findWorkBefore, findWorkAfter - 한 설비에서 어느 시각의 바로 앞과 바로 뒤 작업지시를 읽는다")
    inner class FindNeighborWork {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `시작 시각의 순서로 바로 앞과 바로 뒤를 읽고 자신과 취소된 것은 건너뛴다`() {
                // given: eq03 에 P(06:00), B(08:00), 취소된 것(10:00), X(12:00)
                val bId = idOf(refs.b)
                val p = changeSeed.사출_작업지시를_더한다(refs, refs.eq03, DAY.atTime(6, 0), DAY.atTime(7, 30))
                val cancelled = changeSeed.사출_작업지시를_더한다(refs, refs.eq03, DAY.atTime(10, 0), DAY.atTime(11, 0))
                workOrderMapper.updateStatus(idOf(cancelled), WorkOrderStatus.RELEASED, WorkOrderStatus.CANCELLED)
                val x = changeSeed.사출_작업지시를_더한다(refs, refs.eq03, DAY.atTime(12, 0), DAY.atTime(14, 0))

                // when & then
                assertThat(workOrderChangeMapper.findWorkBefore(refs.eq03, DAY.atTime(8, 0), bId)).isEqualTo(NeighborWorkDto(p, refs.moldId))
                assertThat(workOrderChangeMapper.findWorkAfter(refs.eq03, DAY.atTime(8, 0), bId)).isEqualTo(NeighborWorkDto(x, refs.moldId))
                assertThat(workOrderChangeMapper.findWorkAfter(refs.eq03, DAY.atTime(12, 0), bId)).isNull()
                assertThat(workOrderChangeMapper.findWorkBefore(refs.eq03, DAY.atTime(6, 0), bId)).isNull()
            }
        }
    }

    @Nested
    @DisplayName("countMoldOverlaps - 같은 금형이 그 시간에 다른 설비에 잡혀 있는지 센다")
    inner class CountMoldOverlaps {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `다른 설비에서 시간이 겹치는 같은 금형의 작업지시를 세고 옮길 작업지시 자신은 세지 않는다`() {
                // given: eq03 의 B(08:00 ~ 11:20)를 eq05 로 옮긴다
                val eq05 = checkNotNull(workOrderChangeMapper.findDestination("eq05", refs.moldId)).equipmentId
                val bId = idOf(refs.b)

                // when & then: 자기 자신만 겹치면 0, 다른 작업지시가 겹치면 센다. 끝과 시작이 맞닿은 것은 겹치지 않는다
                assertThat(workOrderChangeMapper.countMoldOverlaps(refs.moldId, eq05, DAY.atTime(9, 0), DAY.atTime(10, 0), bId)).isZero()
                changeSeed.사출_작업지시를_더한다(refs, refs.eq03, DAY.atTime(12, 0), DAY.atTime(14, 0))
                assertThat(workOrderChangeMapper.countMoldOverlaps(refs.moldId, eq05, DAY.atTime(13, 0), DAY.atTime(15, 0), bId)).isEqualTo(1)
                assertThat(workOrderChangeMapper.countMoldOverlaps(refs.moldId, eq05, DAY.atTime(14, 0), DAY.atTime(15, 0), bId)).isZero()
            }
        }
    }

    @Nested
    @DisplayName("findWaitingAssemblies, findLastMoldingWorkDate - 조립과 사출의 순서를 본다")
    inner class AssemblyAndMolding {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그 날보다 앞의 작업일에 잡힌 조립 작업지시를 읽는다`() {
                // given: 조립 D 는 11-25 다
                val assemblyOrderId = checkNotNull(workOrderChangeMapper.findChangeTarget(refs.b)?.parentProductionOrderId)

                // when & then
                assertThat(workOrderChangeMapper.findWaitingAssemblies(assemblyOrderId, LocalDate.of(2026, 11, 26)))
                    .containsExactly(WaitingAssemblyDto(refs.d, "as01", DAY.plusDays(1)))
                assertThat(workOrderChangeMapper.findWaitingAssemblies(assemblyOrderId, DAY.plusDays(1))).isEmpty()
            }

            @Test
            fun `조립 생산오더를 채우는 사출 작업지시의 마지막 작업일을 읽고 취소된 것은 빼다`() {
                // given: 사출 B 와 C 는 11-24 다. 11-26 의 것은 취소됐다
                val assemblyOrderId = checkNotNull(workOrderChangeMapper.findChangeTarget(refs.b)?.parentProductionOrderId)
                val cancelled = changeSeed.사출_작업지시를_더한다(refs, refs.eq03, LocalDateTime.of(2026, 11, 26, 6, 0), LocalDateTime.of(2026, 11, 26, 8, 0))
                workOrderMapper.updateStatus(idOf(cancelled), WorkOrderStatus.RELEASED, WorkOrderStatus.CANCELLED)

                // when & then
                assertThat(workOrderChangeMapper.findLastMoldingWorkDate(assemblyOrderId)).isEqualTo(DAY)
            }
        }
    }

    @Nested
    @DisplayName("updatePlace - 시작하지 않은 작업지시를 다른 자리로 옮긴다")
    inner class UpdatePlace {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `시작하지 않았으면 설비와 작업일과 순번과 시각을 고치고 한 줄이라고 돌려준다`() {
                // given: @BeforeEach 의 사출 B 를 eq05 의 C 뒤로 옮긴다
                val before = checkNotNull(workOrderMapper.findByIdForUpdate(idOf(refs.b)))

                // when
                val updated = workOrderChangeMapper.updatePlace(before.workOrderId, refs.eq05, DAY, 2, DAY.atTime(19, 0), DAY.atTime(23, 10))

                // then
                assertThat(updated).isEqualTo(1)
                assertThat(workOrderMapper.findByIdForUpdate(before.workOrderId)).isEqualTo(
                    before.copy(equipmentId = refs.eq05, seqNo = 2, plannedStartAt = DAY.atTime(19, 0), plannedEndAt = DAY.atTime(23, 10)),
                )
            }

            @Test
            fun `시작한 작업지시면 고치지 않고 0 줄이라고 돌려준다`() {
                // given: 읽은 뒤 설비가 B 를 찍기 시작했다
                val before = checkNotNull(workOrderMapper.findByIdForUpdate(idOf(refs.b)))
                changeSeed.진행_중으로_바꾼다(refs.b)

                // when
                val updated = workOrderChangeMapper.updatePlace(before.workOrderId, refs.eq05, DAY, 2, DAY.atTime(19, 0), DAY.atTime(23, 10))

                // then
                assertThat(updated).isEqualTo(0)
                assertThat(workOrderMapper.findByIdForUpdate(before.workOrderId)?.equipmentId).isEqualTo(refs.eq03)
            }
        }
    }

    private fun idOf(workOrderNo: String): Long = checkNotNull(workOrderMapper.findKeyByWorkOrderNo(workOrderNo)).workOrderId

    companion object {
        private val DAY: LocalDate = WorkOrderChangeSeed.DAY

        // 뺄 작업지시가 없을 때. 번호는 1부터다
        private const val NONE = 0L
    }
}
