package com.minierp.core.mes.quality.mapper

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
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

    @BeforeEach
    fun `불량 유형 둘을 넣는다`() {
        masterFixture.불량_유형("SILVER_STREAK", "은줄")
        masterFixture.불량_유형("SHORT_SHOT", "미성형")
    }

    @Nested
    @DisplayName("findDefectQtyByShift - 작업지시 하나의 불량 수량을 발견한 교대별로 더한다")
    inner class FindDefectQtyByShift {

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

    companion object {
        private val DAY_START: LocalDateTime = LocalDateTime.of(2026, 11, 24, 6, 0)
        private val DAY_END: LocalDateTime = LocalDateTime.of(2026, 11, 25, 6, 0)

        private fun at(
            hour: Int,
            minute: Int,
        ): LocalDateTime = LocalDateTime.of(2026, 11, 24, hour, minute)
    }
}
