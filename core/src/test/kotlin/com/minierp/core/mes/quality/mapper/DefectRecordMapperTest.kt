package com.minierp.core.mes.quality.mapper

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.production.fixture.ProductionFixture
import com.minierp.core.mes.production.fixture.WorkOrderRef
import com.minierp.core.mes.production.fixture.WorkOrderSeed
import com.minierp.core.mes.quality.domain.DefectGroupBy
import com.minierp.core.mes.quality.dto.internal.DefectSummaryRowDto
import com.minierp.core.mes.quality.fixture.DefectSummaryRefs
import com.minierp.core.mes.quality.dto.internal.DefectTimelineRowDto
import com.minierp.core.mes.quality.fixture.DefectSummarySeed
import com.minierp.core.mes.quality.fixture.DefectTimelineRefs
import com.minierp.core.mes.quality.fixture.DefectTimelineSeed
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.groups.Tuple
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.LocalDateTime
import org.assertj.core.api.Assertions.tuple

/** 불량을 교대별로 더하는 SQL 을 실제 Oracle 에서 확인한다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class DefectRecordMapperTest {

    @Autowired
    lateinit var defectRecordMapper: DefectRecordMapper

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var productionFixture: ProductionFixture

    @Autowired
    lateinit var workOrderSeed: WorkOrderSeed

    @Autowired
    lateinit var defectSummarySeed: DefectSummarySeed

    @Autowired
    lateinit var defectTimelineSeed: DefectTimelineSeed

    @Nested
    @DisplayName("findDefectQtyByShift - 작업지시 하나의 불량 수량을 발견한 교대별로 더한다")
    inner class FindDefectQtyByShift {

        private lateinit var workOrder: WorkOrderRef
        private lateinit var other: WorkOrderRef
        private var dayShiftId: Long = 0
        private var nightShiftId: Long = 0

        @BeforeEach
        fun `교대 둘과 화요일의 작업지시 둘, 불량 유형 둘을 넣는다`() {
            val shifts = masterFixture.교대()
            dayShiftId = shifts.first
            nightShiftId = shifts.second
            val workOrders = workOrderSeed.사출_작업지시_둘()
            workOrder = workOrders.first
            other = workOrders.second
            masterFixture.불량_유형("SILVER_STREAK", "은줄")
            masterFixture.불량_유형("SHORT_SHOT", "미성형")
        }

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `유형을 가리지 않고 발견한 시각의 교대마다 더한다`() {
                // given: 주간에 은줄 2개와 미성형 1개, 야간에 은줄 4개
                productionFixture.불량(workOrder, qty = 2, detectedAt = at(7, 10))
                productionFixture.불량(workOrder, qty = 1, detectedAt = at(17, 59), defectTypeCode = "SHORT_SHOT")
                productionFixture.불량(workOrder, qty = 4, detectedAt = at(18, 0))

                // when
                val defects = defectRecordMapper.findDefectQtyByShift(workOrder.workOrderId, DAY_START, DAY_END)

                // then: 교대의 번호 순서다
                assertThat(defects).extracting("shiftId", "defectQty").containsExactly(tuple(dayShiftId, 3L), tuple(nightShiftId, 4L))
            }

            @Test
            fun `작업일 밖에서 발견한 불량은 교대를 비워 따로 더한다`() {
                // given: 야간에 4개, 작업일이 끝난 다음 날 06:05 와 08:00 에 3개와 1개
                productionFixture.불량(workOrder, qty = 4, detectedAt = at(23, 0))
                productionFixture.불량(workOrder, qty = 3, detectedAt = LocalDateTime.of(2026, 11, 25, 6, 5))
                productionFixture.불량(workOrder, qty = 1, detectedAt = LocalDateTime.of(2026, 11, 25, 8, 0))

                // when
                val defects = defectRecordMapper.findDefectQtyByShift(workOrder.workOrderId, DAY_START, DAY_END)

                // then: 시와 분만 보면 다음 날 아침은 주간이지만, 이 작업지시의 주간이 아니다
                assertThat(defects).extracting("shiftId", "defectQty").containsExactly(tuple(nightShiftId, 4L), tuple(null, 4L))
            }

            @Test
            fun `다른 작업지시의 불량은 더하지 않는다`() {
                // given
                productionFixture.불량(workOrder, qty = 2, detectedAt = at(7, 10))
                productionFixture.불량(other, qty = 9, detectedAt = at(7, 20))

                // when & then
                assertThat(defectRecordMapper.findDefectQtyByShift(workOrder.workOrderId, DAY_START, DAY_END))
                    .extracting("shiftId", "defectQty").containsExactly(tuple(dayShiftId, 2L))
            }

            @Test
            fun `불량 기록이 없으면 빈 목록을 돌려준다`() {
                // given: 불량 기록이 없다

                // when & then
                assertThat(defectRecordMapper.findDefectQtyByShift(workOrder.workOrderId, DAY_START, DAY_END)).isEmpty()
            }
        }
    }

    @Nested
    @DisplayName("findDefectSummary - 작업일의 범위에서 만든 수량, 불량, 초기허용불량, 예상 불량 수를 묶음마다 더한다")
    inner class FindDefectSummary {

        private lateinit var refs: DefectSummaryRefs

        @BeforeEach
        fun `시나리오의 공장을 넣는다`() {
            refs = defectSummarySeed.시나리오_공장()
        }

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `설비로 묶으면 설비마다 만든 수량과 불량, 금형의 수율로 낸 예상 불량 수를 더한다`() {
                // given: 시나리오의 공장은 @BeforeEach 에서 넣는다

                // when
                val rows = defectRecordMapper.findDefectSummary(DAY_24, DAY_24, DefectGroupBy.EQUIPMENT, null, null)

                // then: DEF-02, DEF-03. 순서는 서비스가 정한다
                assertThat(rows.map(::rowOf)).containsExactlyInAnyOrder(
                    tuple("eq03", 1000L, 70L, 20L, "50"),
                    tuple("eq05", 200L, 40L, 0L, "20"),
                )
            }

            @Test
            fun `라인으로 묶으면 금형이 섞여도 작업지시마다의 예상 불량 수를 더하고 범위 밖의 작업일은 세지 않는다`() {
                // given: 11-25 의 작업지시 C 는 범위 밖이다

                // when
                val rows = defectRecordMapper.findDefectSummary(DAY_24, DAY_24, DefectGroupBy.LINE, null, null)

                // then: DEF-01, DEF-03. 1,000 x 0.05 + 200 x 0.10 = 70
                assertThat(rows.map(::rowOf)).containsExactly(tuple("사출 1라인", 1200L, 110L, 20L, "70"))
            }

            @Test
            fun `품목으로 묶으면 생산오더의 품목마다 더한다`() {
                // given: 시나리오의 공장은 @BeforeEach 에서 넣는다

                // when
                val rows = defectRecordMapper.findDefectSummary(DAY_24, DAY_25, DefectGroupBy.ITEM, null, null)

                // then: 이틀이면 S-LH 는 작업지시 A 와 C 를 더한다
                assertThat(rows.map(::rowOf)).containsExactlyInAnyOrder(
                    tuple("S-LH", 1400L, 74L, 20L, "70"),
                    tuple("S-RH", 200L, 40L, 0L, "20"),
                )
            }

            @Test
            fun `불량 유형으로 묶으면 유형마다 불량을 더하고 만든 수량은 거른 범위 전체이며 예상은 비운다`() {
                // given: 시나리오의 공장은 @BeforeEach 에서 넣는다

                // when
                val rows = defectRecordMapper.findDefectSummary(DAY_24, DAY_24, DefectGroupBy.DEFECT_TYPE, null, null)

                // then: DEF-04, DEF-06
                assertThat(rows.map(::rowOf)).containsExactlyInAnyOrder(
                    tuple("SHORT", 1200L, 60L, 0L, null),
                    tuple("BURR", 1200L, 30L, 0L, null),
                    tuple("STARTUP", 1200L, 20L, 20L, null),
                )
                assertThat(rows.single { it.groupKey == "STARTUP" }.groupName).isEqualTo("초기허용불량")
            }

            @Test
            fun `설비로 거르고 불량 유형으로 묶으면 그 설비가 만든 수량이 분모다`() {
                // given: 시나리오의 공장은 @BeforeEach 에서 넣는다

                // when
                val rows = defectRecordMapper.findDefectSummary(DAY_24, DAY_24, DefectGroupBy.DEFECT_TYPE, refs.eq03, null)

                // then: DEF-05
                assertThat(rows.map(::rowOf)).containsExactlyInAnyOrder(
                    tuple("SHORT", 1000L, 50L, 0L, null),
                    tuple("STARTUP", 1000L, 20L, 20L, null),
                )
            }

            @Test
            fun `품목으로 거르면 그 품목의 작업지시만 센다`() {
                // given: 시나리오의 공장은 @BeforeEach 에서 넣는다

                // when
                val rows = defectRecordMapper.findDefectSummary(DAY_24, DAY_24, DefectGroupBy.EQUIPMENT, null, refs.semiRh)

                // then
                assertThat(rows.map(::rowOf)).containsExactly(tuple("eq05", 200L, 40L, 0L, "20"))
            }

            @Test
            fun `묶는 기준을 비우면 거른 범위 전체를 한 줄로 더한다`() {
                // given: 시나리오의 공장은 @BeforeEach 에서 넣는다

                // when
                val rows = defectRecordMapper.findDefectSummary(DAY_24, DAY_25, null, null, null)

                // then: DEF-07. 400 x 0.05 = 20 이 더해져 예상은 90
                assertThat(rows.map(::rowOf)).containsExactly(tuple("TOTAL", 1600L, 114L, 20L, "90"))
            }

            @Test
            fun `작업지시가 없는 기간이면 묶음은 비고 전체는 0 인 한 줄이다`() {
                // given: 11-30 에는 작업지시가 없다
                val empty = LocalDate.of(2026, 11, 30)

                // when & then
                assertThat(defectRecordMapper.findDefectSummary(empty, empty, DefectGroupBy.EQUIPMENT, null, null)).isEmpty()
                assertThat(defectRecordMapper.findDefectSummary(empty, empty, null, null, null).map(::rowOf))
                    .containsExactly(tuple("TOTAL", 0L, 0L, 0L, "0"))
            }
        }
    }

    @Nested
    @DisplayName("findDefectTimeline - 시각의 범위를 칸으로 나눠 칸과 유형마다 불량을 더한다")
    inner class FindDefectTimeline {

        private lateinit var refs: DefectTimelineRefs

        @BeforeEach
        fun `시나리오의 공장을 넣는다`() {
            refs = defectTimelineSeed.시나리오_공장()
        }

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `설비를 1시간 칸으로 보면 찾은 시각의 칸과 유형마다 더하고 불량이 없는 칸도 0 으로 낸다`() {
                // given: 시나리오의 공장은 @BeforeEach 에서 넣는다

                // when
                val rows = defectRecordMapper.findDefectTimeline(DAY_START, DAY_END, 1, 168, refs.eq05, null)

                // then: DTL-01, DTL-04, DTL-06. eq03 의 SHORT 7 과 11-25 06:03 의 SHORT 5 는 들지 않는다
                assertThat(rows.map { it.bucketStart }.distinct()).hasSize(24).startsWith(DAY_START).endsWith(LocalDateTime.of(2026, 11, 25, 5, 0))
                assertThat(rows.filter { it.defectTypeCode != null }.map(::timelineRowOf)).containsExactlyInAnyOrder(
                    tuple(at(8, 0), "STARTUP", 2L, 2L),
                    tuple(at(10, 0), "BURR", 20L, 0L),
                    tuple(at(10, 0), "SHORT", 3L, 0L),
                    tuple(at(13, 0), "BURR", 1L, 0L),
                    tuple(at(19, 0), "SHORT", 4L, 0L),
                    tuple(LocalDateTime.of(2026, 11, 25, 5, 0), "BURR", 2L, 0L),
                )
                assertThat(rows.filter { it.defectTypeCode == null }.map(::timelineRowOf))
                    .hasSize(19)
                    .allSatisfy { assertThat(it.toList().drop(1)).containsExactly(null, 0L, 0L) }
            }

            @Test
            fun `교대 칸이면 06시와 18시에 나눠 더한다`() {
                // given: 시나리오의 공장은 @BeforeEach 에서 넣는다

                // when
                val rows = defectRecordMapper.findDefectTimeline(DAY_START, DAY_END, 12, 62, refs.eq05, null)

                // then: DTL-02
                assertThat(rows.map(::timelineRowOf)).containsExactlyInAnyOrder(
                    tuple(at(6, 0), "STARTUP", 2L, 2L),
                    tuple(at(6, 0), "BURR", 21L, 0L),
                    tuple(at(6, 0), "SHORT", 3L, 0L),
                    tuple(at(18, 0), "SHORT", 4L, 0L),
                    tuple(at(18, 0), "BURR", 2L, 0L),
                )
            }

            @Test
            fun `작업일 이틀을 보면 늦게 찾은 불량은 다음 작업일의 칸에 든다`() {
                // given: 시나리오의 공장은 @BeforeEach 에서 넣는다

                // when
                val rows = defectRecordMapper.findDefectTimeline(DAY_START, DAY_END.plusDays(1), 1, 168, refs.eq05, null)

                // then: DTL-04
                assertThat(rows.map { it.bucketStart }.distinct()).hasSize(48)
                assertThat(rows.filter { it.bucketStart?.isBefore(DAY_END) == false && it.defectTypeCode != null }.map(::timelineRowOf)).containsExactlyInAnyOrder(
                    tuple(DAY_END, "SHORT", 5L, 0L),
                    tuple(DAY_END.plusHours(1), "BURR", 1L, 0L),
                )
            }

            @Test
            fun `작업지시로 보면 그 작업지시의 불량만 세고 작업일이 끝난 뒤 찾은 불량의 칸까지 늘린다`() {
                // given: 작업지시 D 는 11-25 06:03 에 SHORT 5 를 늦게 찾았다

                // when
                val rows = defectRecordMapper.findDefectTimeline(DAY_START, DAY_END, 1, 168, null, refs.workOrderD)

                // then: DTL-03, DTL-04. 같은 설비의 작업지시 B 와 E 의 불량은 들지 않는다
                assertThat(rows.map { it.bucketStart }.distinct()).hasSize(25).endsWith(DAY_END)
                assertThat(rows.filter { it.defectTypeCode != null }.map(::timelineRowOf)).containsExactlyInAnyOrder(
                    tuple(at(19, 0), "SHORT", 4L, 0L),
                    tuple(LocalDateTime.of(2026, 11, 25, 5, 0), "BURR", 2L, 0L),
                    tuple(DAY_END, "SHORT", 5L, 0L),
                )
            }

            @Test
            fun `작업지시로 볼 때 칸의 상한을 넘겨 찾은 불량은 칸을 늘리지 않고 칸이 빈 줄로 따로 낸다`() {
                // given: 작업지시 D 의 불량 하나를 한 달 뒤에 찾았다
                productionFixture.불량(WorkOrderRef(refs.workOrderD, refs.eq05), 3, LocalDateTime.of(2026, 12, 24, 8, 0), "BURR")

                // when
                val rows = defectRecordMapper.findDefectTimeline(DAY_START, DAY_END, 1, 168, null, refs.workOrderD)

                // then: DTL-04. 칸은 7 작업일(168칸)에서 멈춘다
                assertThat(rows.mapNotNull { it.bucketStart }.distinct()).hasSize(168).endsWith(DAY_START.plusHours(167))
                assertThat(rows.filter { it.bucketStart == null }.map(::timelineRowOf)).containsExactly(tuple(null, "BURR", 3L, 0L))
            }

            @Test
            fun `불량이 하나도 없는 범위면 모든 칸을 0 으로 낸다`() {
                // given: 11-30 에는 불량이 없다
                val from = LocalDateTime.of(2026, 11, 30, 6, 0)

                // when
                val rows = defectRecordMapper.findDefectTimeline(from, from.plusDays(1), 12, 62, refs.eq05, null)

                // then
                assertThat(rows.map(::timelineRowOf)).containsExactly(
                    tuple(from, null, 0L, 0L),
                    tuple(from.plusHours(12), null, 0L, 0L),
                )
            }
        }
    }

    companion object {
        private val DAY_24: LocalDate = DefectSummarySeed.DAY_24
        private val DAY_25: LocalDate = DefectSummarySeed.DAY_25
        private val DAY_START: LocalDateTime = LocalDateTime.of(2026, 11, 24, 6, 0)

        // 예상 불량 수는 수율과 곱한 소수라 자릿수를 떼어 글로 견준다
        private fun rowOf(row: DefectSummaryRowDto): Tuple =
            tuple(row.groupKey, row.producedQty, row.defectQty, row.startupScrapQty, row.expectedDefectQty?.stripTrailingZeros()?.toPlainString())
        private val DAY_END: LocalDateTime = LocalDateTime.of(2026, 11, 25, 6, 0)

        private fun timelineRowOf(row: DefectTimelineRowDto): Tuple = tuple(row.bucketStart, row.defectTypeCode, row.defectQty, row.startupScrapQty)

        private fun at(
            hour: Int,
            minute: Int,
        ): LocalDateTime = LocalDateTime.of(2026, 11, 24, hour, minute)
    }
}
