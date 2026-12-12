package com.minierp.core.mes.production.mapper

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.production.domain.CycleLog
import com.minierp.core.mes.production.dto.internal.ProcessTrendRowDto
import com.minierp.core.mes.production.fixture.ProcessTrendRefs
import com.minierp.core.mes.production.fixture.ProcessTrendSeed
import com.minierp.core.mes.production.fixture.ProductionFixture
import com.minierp.core.mes.production.fixture.WorkOrderRef
import com.minierp.core.mes.production.fixture.WorkOrderSeed
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.recursive.comparison.RecursiveComparisonConfiguration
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

    @Autowired
    lateinit var processTrendSeed: ProcessTrendSeed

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

    @Nested
    @DisplayName("findProcessTrend - 칸마다 사이클 수와 공정값의 평균, 최소, 최대를 낸다")
    inner class FindProcessTrend {

        private lateinit var refs: ProcessTrendRefs

        @BeforeEach
        fun `공정값 추이의 시나리오 공장을 넣는다`() {
            refs = processTrendSeed.시나리오_공장()
        }

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `설비를 1시간 칸으로 보면 사이클이 있는 칸과 기간 전체를 낸다`() {
                // given: 시나리오 공장. 12-02 07:00 의 E 는 작업일 밖이다

                // when
                val rows = cycleLogMapper.findProcessTrend(TREND_START, TREND_END, 1, refs.eq05, null)

                // then: 전체의 평균은 다섯 사이클의 평균이다(금형 온도 61.4, 칸 평균의 평균 63 이 아니다)
                assertTrendRows(
                    rows,
                    injection(trendAt(1, 10), 3, cycleTime = t("41", "40", "43"), moldTemp = t("55", "45", "60"), pressure = t("110", "100", "130")),
                    injection(trendAt(1, 19), 2, cycleTime = t("50", "50", "50"), moldTemp = t("71", "70", "72"), pressure = t("91", "90", "92")),
                    injection(null, 5, cycleTime = t("44.6", "40", "50"), moldTemp = t("61.4", "45", "72"), pressure = t("102.4", "90", "130")),
                )
            }

            @Test
            fun `교대 칸으로 보면 주간과 야간의 시작 시각으로 낸다`() {
                // given: 시나리오 공장

                // when
                val rows = cycleLogMapper.findProcessTrend(TREND_START, TREND_END, 12, refs.eq05, null)

                // then
                assertTrendRows(
                    rows,
                    injection(trendAt(1, 6), 3, cycleTime = t("41", "40", "43"), moldTemp = t("55", "45", "60"), pressure = t("110", "100", "130")),
                    injection(trendAt(1, 18), 2, cycleTime = t("50", "50", "50"), moldTemp = t("71", "70", "72"), pressure = t("91", "90", "92")),
                    injection(null, 5, cycleTime = t("44.6", "40", "50"), moldTemp = t("61.4", "45", "72"), pressure = t("102.4", "90", "130")),
                )
            }

            @Test
            fun `작업지시로 보면 같은 설비의 다른 작업지시 사이클은 세지 않는다`() {
                // given: 시나리오 공장. 같은 날 eq05 의 B 가 10시에 세 번 찍었다

                // when
                val rows = cycleLogMapper.findProcessTrend(TREND_START, TREND_END, 1, null, refs.workOrderD)

                // then
                assertTrendRows(
                    rows,
                    injection(trendAt(1, 19), 2, cycleTime = t("50", "50", "50"), moldTemp = t("71", "70", "72"), pressure = t("91", "90", "92")),
                    injection(null, 2, cycleTime = t("50", "50", "50"), moldTemp = t("71", "70", "72"), pressure = t("91", "90", "92")),
                )
            }

            @Test
            fun `조립 설비는 사이클 타임만 있고 나머지 공정값은 비어 있다`() {
                // given: 시나리오 공장. eq18 은 10시에 사이클 타임 30초로 한 번 찍었다

                // when
                val rows = cycleLogMapper.findProcessTrend(TREND_START, TREND_END, 1, refs.eq18, null)

                // then
                assertTrendRows(
                    rows,
                    assembly(trendAt(1, 10), 1, t("30", "30", "30")),
                    assembly(null, 1, t("30", "30", "30")),
                )
            }

            @Test
            fun `여러 작업일을 보면 다음 작업일의 칸도 낸다`() {
                // given: 시나리오 공장

                // when
                val rows = cycleLogMapper.findProcessTrend(TREND_START, TREND_START.plusDays(2), 1, refs.eq05, null)

                // then
                assertThat(rows).extracting("bucketStart", "cycleCount").containsExactly(
                    tuple(trendAt(1, 10), 3L),
                    tuple(trendAt(1, 19), 2L),
                    tuple(trendAt(2, 7), 1L),
                    tuple(null, 6L),
                )
            }

            @Test
            fun `자정을 넘긴 사이클은 다음 날의 파티션에 있어도 같은 작업일의 칸에 들고 작업일이 끝나는 06시는 들지 않는다`() {
                // given: 시나리오 공장에 D 의 사이클 넷을 더 넣는다. 23:59:59 와 00:00:00 은 다른 파티션이다
                val d = WorkOrderRef(refs.workOrderD, refs.eq05)
                processTrendSeed.사출(d, trendAt(1, 23).plusMinutes(59).plusSeconds(59), "50", "70", "90")
                processTrendSeed.사출(d, trendAt(2, 0), "50", "70", "90")
                processTrendSeed.사출(d, trendAt(2, 5).plusMinutes(59).plusSeconds(59), "50", "70", "90")
                processTrendSeed.사출(d, trendAt(2, 6), "50", "70", "90")

                // when
                val rows = cycleLogMapper.findProcessTrend(TREND_START, TREND_END, 1, refs.eq05, null)

                // then: 06:00 의 것과 07:00 의 E 는 들지 않는다
                assertThat(rows).extracting("bucketStart", "cycleCount").containsExactly(
                    tuple(trendAt(1, 10), 3L),
                    tuple(trendAt(1, 19), 2L),
                    tuple(trendAt(1, 23), 1L),
                    tuple(trendAt(2, 0), 1L),
                    tuple(trendAt(2, 5), 1L),
                    tuple(null, 8L),
                )
            }

            @Test
            fun `사이클이 없는 기간이면 칸을 내지 않는다`() {
                // given: 시나리오 공장. 12-03 에는 사이클이 없다

                // when
                val rows = cycleLogMapper.findProcessTrend(TREND_START.plusDays(2), TREND_START.plusDays(3), 1, refs.eq05, null)

                // then: 기간 전체의 줄은 없거나 사이클 0 이다
                assertThat(rows.filter { it.bucketStart != null }).isEmpty()
                assertThat(rows.filter { it.bucketStart == null }).allSatisfy { assertThat(it.cycleCount).isZero() }
            }
        }
    }

    private fun assertTrendRows(
        actual: List<ProcessTrendRowDto>,
        vararg expected: ProcessTrendRowDto,
    ) {
        val comparesNumbersByValue = RecursiveComparisonConfiguration.builder()
            .withComparatorForType(BigDecimal::compareTo, BigDecimal::class.java)
            .build()
        assertThat(actual).usingRecursiveFieldByFieldElementComparator(comparesNumbersByValue).containsExactly(*expected)
    }

    /** 평균, 최소, 최대 */
    private fun t(
        avg: String,
        min: String,
        max: String,
    ): Triple<BigDecimal, BigDecimal, BigDecimal> = Triple(BigDecimal(avg), BigDecimal(min), BigDecimal(max))

    /** 사출 설비의 줄. 시나리오에서 1 로 둔 공정값 다섯은 평균, 최소, 최대가 모두 1 이다. */
    private fun injection(
        bucketStart: LocalDateTime?,
        cycleCount: Long,
        cycleTime: Triple<BigDecimal, BigDecimal, BigDecimal>,
        moldTemp: Triple<BigDecimal, BigDecimal, BigDecimal>,
        pressure: Triple<BigDecimal, BigDecimal, BigDecimal>,
    ): ProcessTrendRowDto {
        val one = BigDecimal.ONE
        return ProcessTrendRowDto(
            bucketStart, cycleCount,
            cycleTime.first, cycleTime.second, cycleTime.third,
            one, one, one,
            moldTemp.first, moldTemp.second, moldTemp.third,
            one, one, one,
            pressure.first, pressure.second, pressure.third,
            one, one, one,
            one, one, one,
            one, one, one,
        )
    }

    /** 조립 설비의 줄. 사이클 타임 말고는 비어 있다. */
    private fun assembly(
        bucketStart: LocalDateTime?,
        cycleCount: Long,
        cycleTime: Triple<BigDecimal, BigDecimal, BigDecimal>,
    ) = ProcessTrendRowDto(
        bucketStart, cycleCount,
        cycleTime.first, cycleTime.second, cycleTime.third,
        null, null, null, null, null, null, null, null, null, null, null, null,
        null, null, null, null, null, null, null, null, null,
    )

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
        private val TREND_START: LocalDateTime = trendAt(1, 6)
        private val TREND_END: LocalDateTime = trendAt(2, 6)

        /** 공정값 추이의 시나리오는 12월이다. 11-24 는 위의 작업지시 둘이 근무 달력에 넣는다 */
        private fun trendAt(
            dayOfMonth: Int,
            hour: Int,
        ): LocalDateTime = LocalDateTime.of(2026, 12, dayOfMonth, hour, 0)

        private fun at(
            dayOfMonth: Int,
            hour: Int,
            minute: Int,
            second: Int = 0,
        ): LocalDateTime = LocalDateTime.of(2026, 11, dayOfMonth, hour, minute, second)
    }
}
