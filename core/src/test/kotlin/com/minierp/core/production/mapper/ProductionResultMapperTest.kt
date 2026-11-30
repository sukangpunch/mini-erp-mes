package com.minierp.core.production.mapper

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.production.fixture.ProductionFixture
import com.minierp.core.production.fixture.WorkOrderRef
import com.minierp.core.production.fixture.WorkOrderSeed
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
import com.minierp.core.production.domain.ProductionResult
import com.minierp.core.production.domain.ResultStatus

/** 생산실적을 넣거나 고치는 SQL 을 실제 Oracle 에서 확인한다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class ProductionResultMapperTest {

    @Autowired
    lateinit var productionResultMapper: ProductionResultMapper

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
    @DisplayName("mergeProductionResult - 실적이 없으면 넣고 있으면 고친다")
    inner class MergeProductionResult {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `없으면 넣는다`() {
                // given
                val result = result(dayShiftId, cycleCount = 30, producedQty = 60, defectQty = 2, goodQty = 58)

                // when
                productionResultMapper.mergeProductionResult(result)

                // then
                assertThat(productionResultMapper.findByWorkOrderId(workOrder.workOrderId)).containsExactly(result)
            }

            @Test
            fun `같은 작업지시와 교대의 줄이 있으면 숫자만 고치고 줄이 늘지 않는다`() {
                // given
                productionResultMapper.mergeProductionResult(result(dayShiftId, 30, 60, 2, 58))

                // when
                productionResultMapper.mergeProductionResult(result(dayShiftId, 40, 80, 3, 77))

                // then
                assertThat(productionResultMapper.findByWorkOrderId(workOrder.workOrderId)).containsExactly(result(dayShiftId, 40, 80, 3, 77))
            }

            @Test
            fun `고칠 때 상태와 마감한 시각은 건드리지 않는다`() {
                // given: 이미 마감된 실적
                val closedAt = LocalDateTime.of(2026, 11, 24, 18, 0)
                productionResultMapper.mergeProductionResult(result(dayShiftId, 30, 60, 2, 58).copy(status = ResultStatus.CLOSED, closedAt = closedAt))

                // when: 다시 계산한 값을 열린 상태로 넘겨도
                productionResultMapper.mergeProductionResult(result(dayShiftId, 31, 62, 2, 60))

                // then: 숫자만 바뀌고 마감은 그대로다
                assertThat(productionResultMapper.findByWorkOrderId(workOrder.workOrderId))
                    .containsExactly(result(dayShiftId, 31, 62, 2, 60).copy(status = ResultStatus.CLOSED, closedAt = closedAt))
            }
        }
    }

    @Nested
    @DisplayName("findByWorkOrderId - 작업지시 하나의 실적을 읽는다")
    inner class FindByWorkOrderId {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그 작업지시의 실적만 교대의 번호 순서로 돌려준다`() {
                // given
                productionResultMapper.mergeProductionResult(result(nightShiftId, 960, 1920, 16, 1904))
                productionResultMapper.mergeProductionResult(result(dayShiftId, 880, 1760, 20, 1740))
                productionResultMapper.mergeProductionResult(result(dayShiftId, 1, 2, 0, 2).copy(workOrderId = other.workOrderId))

                // when
                val results = productionResultMapper.findByWorkOrderId(workOrder.workOrderId)

                // then
                assertThat(results).extracting("shiftId").containsExactly(dayShiftId, nightShiftId)
            }

            @Test
            fun `실적이 없으면 빈 목록을 돌려준다`() {
                // given: 실적이 없다

                // when & then
                assertThat(productionResultMapper.findByWorkOrderId(workOrder.workOrderId)).isEmpty()
            }
        }
    }

    private fun result(
        shiftId: Long,
        cycleCount: Long,
        producedQty: Long,
        defectQty: Long,
        goodQty: Long,
    ) = ProductionResult(workOrder.workOrderId, shiftId, cycleCount, producedQty, defectQty, goodQty, ResultStatus.OPEN, closedAt = null)
}
