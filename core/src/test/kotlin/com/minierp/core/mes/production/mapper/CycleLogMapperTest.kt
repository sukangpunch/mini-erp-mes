package com.minierp.core.mes.production.mapper

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.production.domain.CycleLog
import com.minierp.core.mes.production.fixture.ProductionFixture
import com.minierp.core.mes.production.fixture.WorkOrderRef
import com.minierp.core.mes.production.fixture.WorkOrderSeed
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
import java.time.LocalDateTime
import org.assertj.core.api.Assertions.tuple

/** 사이클을 교대별로 세는 SQL 을 실제 Oracle 에서 확인한다. 작업일은 2026-11-24 화요일(06시 ~ 수요일 06시)이다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class CycleLogMapperTest {

    @Autowired
    lateinit var cycleLogMapper: CycleLogMapper

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var productionFixture: ProductionFixture

    @Autowired
    lateinit var workOrderSeed: WorkOrderSeed

    private lateinit var workOrder: WorkOrderRef
    private lateinit var other: WorkOrderRef
    private var dayShiftId: Long = 0
    private var nightShiftId: Long = 0

    @BeforeEach
    fun `교대 둘과 화요일의 작업지시 둘을 넣는다`() {
        val shifts = masterFixture.교대()
        dayShiftId = shifts.first
        nightShiftId = shifts.second
        val workOrders = workOrderSeed.사출_작업지시_둘()
        workOrder = workOrders.first
        other = workOrders.second
    }

    @Nested
    @DisplayName("countByShift - 작업지시 하나의 사이클을 교대별로 센다")
    inner class CountByShift {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `교대마다 사이클 수와 마지막으로 찍힌 시각을 돌려준다`() {
                // given: 주간에 3번(07:00부터 45초마다), 야간에 2번(18:00부터)
                productionFixture.사이클(workOrder, count = 3, from = at(24, 7, 0))
                productionFixture.사이클(workOrder, count = 2, from = at(24, 18, 0))

                // when
                val counts = cycleLogMapper.countByShift(workOrder.workOrderId, DAY_START, DAY_END)

                // then: 교대의 번호 순서다
                assertThat(counts).extracting("shiftId", "cycleCount", "lastOccurredAt").containsExactly(
                    tuple(dayShiftId, 3L, at(24, 7, 1, 30)),
                    tuple(nightShiftId, 2L, at(24, 18, 0, 45)),
                )
            }

            @Test
            fun `경계의 시각은 시작하는 교대에 들고 자정을 넘긴 새벽은 야간이다`() {
                // given: 06:00:00, 17:59:59, 18:00:00, 다음 날 05:59:59
                productionFixture.사이클(workOrder, count = 1, from = at(24, 6, 0))
                productionFixture.사이클(workOrder, count = 1, from = at(24, 17, 59, 59))
                productionFixture.사이클(workOrder, count = 1, from = at(24, 18, 0))
                productionFixture.사이클(workOrder, count = 1, from = at(25, 5, 59, 59))

                // when
                val counts = cycleLogMapper.countByShift(workOrder.workOrderId, DAY_START, DAY_END)

                // then
                assertThat(counts).extracting("shiftId", "cycleCount").containsExactly(tuple(dayShiftId, 2L), tuple(nightShiftId, 2L))
            }

            @Test
            fun `시각의 범위 밖에 찍힌 것과 다른 작업지시의 것은 세지 않는다`() {
                // given: 범위는 from 이상 to 미만이다
                productionFixture.사이클(workOrder, count = 1, from = at(24, 7, 0))
                productionFixture.사이클(workOrder, count = 1, from = at(24, 5, 59, 59))
                productionFixture.사이클(workOrder, count = 1, from = at(25, 6, 0))
                productionFixture.사이클(other, count = 5, from = at(24, 8, 0))

                // when
                val counts = cycleLogMapper.countByShift(workOrder.workOrderId, DAY_START, DAY_END)

                // then
                assertThat(counts).extracting("shiftId", "cycleCount").containsExactly(tuple(dayShiftId, 1L))
            }

            @Test
            fun `어느 교대에도 들지 않는 사이클은 버리지 않고 교대를 비워 돌려준다`() {
                // given: 교대 테이블이 하루를 다 덮지 않는다. 야간을 지워 주간만 남긴다
                masterFixture.교대를_지운다("야간")
                productionFixture.사이클(workOrder, count = 2, from = at(24, 7, 0))
                productionFixture.사이클(workOrder, count = 3, from = at(24, 18, 0))

                // when
                val counts = cycleLogMapper.countByShift(workOrder.workOrderId, DAY_START, DAY_END)

                // then: 조용히 빠지면 찍은 것이 실적에서 사라진다
                assertThat(counts).extracting("shiftId", "cycleCount").containsExactly(tuple(dayShiftId, 2L), tuple(null, 3L))
            }

            @Test
            fun `사이클이 없으면 빈 목록을 돌려준다`() {
                // given: 사이클이 없다

                // when & then
                assertThat(cycleLogMapper.countByShift(workOrder.workOrderId, DAY_START, DAY_END)).isEmpty()
            }
        }
    }

    @Nested
    @DisplayName("mergeCycleLog - 같은 설비, 같은 순번이 없을 때만 넣는다")
    inner class MergeCycleLog {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `없으면 넣고 1 을 돌려준다`() {
                // given
                val cycle = cycle(1201, at(24, 14, 5, 10))

                // when
                val inserted = cycleLogMapper.mergeCycleLog(cycle)

                // then
                assertThat(inserted).isEqualTo(1)
                assertThat(productionFixture.사이클_기록(workOrder.equipmentId)).containsExactly(cycle)
            }

            @Test
            fun `같은 설비, 같은 순번이 있으면 내용이 달라도 고치지 않고 0 을 돌려준다`() {
                // given
                val first = cycle(1201, at(24, 14, 5, 10))
                cycleLogMapper.mergeCycleLog(first)

                // when
                val inserted = cycleLogMapper.mergeCycleLog(cycle(1201, at(25, 9, 0)))

                // then
                assertThat(inserted).isEqualTo(0)
                assertThat(productionFixture.사이클_기록(workOrder.equipmentId)).containsExactly(first)
            }
        }
    }

    @Nested
    @DisplayName("findCycleLog - 설비와 순번으로 사이클 하나를 읽는다")
    inner class FindCycleLog {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `있으면 그 줄을 돌려준다`() {
                // given
                val cycle = cycle(1201, at(24, 14, 5, 10))
                cycleLogMapper.mergeCycleLog(cycle)
                cycleLogMapper.mergeCycleLog(cycle(1202, at(24, 14, 5, 52)))

                // when & then
                assertThat(cycleLogMapper.findCycleLog(workOrder.equipmentId, 1201)).isEqualTo(cycle)
            }

            @Test
            fun `없으면 null 을 돌려준다`() {
                // given: 사이클이 없다

                // when & then
                assertThat(cycleLogMapper.findCycleLog(workOrder.equipmentId, 1201)).isNull()
            }
        }
    }

    private fun cycle(
        cycleSeq: Long,
        occurredAt: LocalDateTime,
    ) = CycleLog(
        workOrder.equipmentId, cycleSeq, workOrder.workOrderId, occurredAt, BigDecimal("42.3"),
        BigDecimal("250.4"), BigDecimal("60.2"), BigDecimal("80.1"), BigDecimal("140.3"), BigDecimal("55"), BigDecimal("4.41"), BigDecimal("8"),
    )

    companion object {
        private val DAY_START: LocalDateTime = at(24, 6, 0)
        private val DAY_END: LocalDateTime = at(25, 6, 0)

        private fun at(
            dayOfMonth: Int,
            hour: Int,
            minute: Int,
            second: Int = 0,
        ): LocalDateTime = LocalDateTime.of(2026, 11, dayOfMonth, hour, minute, second)
    }
}
