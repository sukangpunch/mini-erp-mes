package com.minierp.core.mes.production.mapper

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.production.fixture.ProductionFixture
import com.minierp.core.mes.production.fixture.WorkOrderRef
import com.minierp.core.mes.production.fixture.WorkOrderSeed
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.tuple
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime
import com.minierp.core.mes.production.domain.ProductionResult
import com.minierp.core.mes.production.domain.ResultStatus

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
            fun `열린 줄을 고칠 때 상태와 마감한 시각은 건드리지 않는다`() {
                // given
                productionResultMapper.mergeProductionResult(result(dayShiftId, 30, 60, 2, 58))

                // when: 다시 계산한 값을 넘긴다
                productionResultMapper.mergeProductionResult(result(dayShiftId, 31, 62, 2, 60))

                // then
                assertThat(productionResultMapper.findByWorkOrderId(workOrder.workOrderId)).extracting("status", "closedAt")
                    .containsExactly(tuple(ResultStatus.OPEN, null))
            }

            @Test
            fun `마감된 줄은 숫자도 고치지 않는다`() {
                // given: 이미 마감되어 재고에 들어간 실적. 늦게 온 기록을 맞추는 것은 정정의 일이다(RES-08)
                val closed = result(dayShiftId, 30, 60, 2, 58).copy(status = ResultStatus.CLOSED, closedAt = CLOSED_AT)
                productionResultMapper.mergeProductionResult(closed)

                // when
                productionResultMapper.mergeProductionResult(result(dayShiftId, 31, 62, 2, 60))

                // then
                assertThat(productionResultMapper.findByWorkOrderId(workOrder.workOrderId)).containsExactly(closed)
            }
        }
    }

    @Nested
    @DisplayName("closeProductionResult - 열린 실적 하나를 마감한다")
    inner class CloseProductionResult {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `열린 실적을 마감하고 1 을 돌려준다`() {
                // given
                productionResultMapper.mergeProductionResult(result(dayShiftId, 30, 60, 2, 58))

                // when
                val closedCount = productionResultMapper.closeProductionResult(workOrder.workOrderId, dayShiftId, CLOSED_AT)

                // then
                assertThat(closedCount).isEqualTo(1)
                assertThat(productionResultMapper.findByWorkOrderId(workOrder.workOrderId)).extracting("status", "closedAt")
                    .containsExactly(tuple(ResultStatus.CLOSED, CLOSED_AT))
            }

            @Test
            fun `이미 마감된 실적은 건드리지 않고 0 을 돌려준다`() {
                // given: 먼저 마감한 시각이 남아야 한다
                productionResultMapper.mergeProductionResult(result(dayShiftId, 30, 60, 2, 58))
                productionResultMapper.closeProductionResult(workOrder.workOrderId, dayShiftId, CLOSED_AT)

                // when
                val closedCount = productionResultMapper.closeProductionResult(workOrder.workOrderId, dayShiftId, CLOSED_AT.plusHours(1))

                // then
                assertThat(closedCount).isEqualTo(0)
                assertThat(productionResultMapper.findByWorkOrderId(workOrder.workOrderId)).extracting("closedAt").containsExactly(CLOSED_AT)
            }
        }
    }

    @Nested
    @DisplayName("correctClosedResult - 마감된 실적의 숫자를 고친다")
    inner class CorrectClosedResult {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `마감된 줄의 숫자만 고치고 상태와 마감한 시각은 그대로 둔다`() {
                // given
                productionResultMapper.mergeProductionResult(result(dayShiftId, 52, 104, 2, 102).copy(status = ResultStatus.CLOSED, closedAt = CLOSED_AT))

                // when
                val correctedCount = productionResultMapper.correctClosedResult(result(dayShiftId, 52, 104, 5, 99))

                // then
                assertThat(correctedCount).isEqualTo(1)
                assertThat(productionResultMapper.findByWorkOrderId(workOrder.workOrderId))
                    .containsExactly(result(dayShiftId, 52, 104, 5, 99).copy(status = ResultStatus.CLOSED, closedAt = CLOSED_AT))
            }

            @Test
            fun `열린 줄은 고치지 않고 0 을 돌려준다`() {
                // given: 열린 줄은 다시 계산할 때 mergeProductionResult 가 고친다
                productionResultMapper.mergeProductionResult(result(dayShiftId, 30, 60, 2, 58))

                // when & then
                assertThat(productionResultMapper.correctClosedResult(result(dayShiftId, 31, 62, 2, 60))).isZero()
            }
        }
    }

    @Nested
    @DisplayName("sumClosedGoodQty - 생산오더의 마감된 양품을 더한다")
    inner class SumClosedGoodQty {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그 생산오더의 작업지시들에서 마감된 실적의 양품만 더한다`() {
                // given: 두 작업지시의 마감된 양품 58 + 40, 열린 양품 1904
                productionResultMapper.mergeProductionResult(result(dayShiftId, 30, 60, 2, 58).copy(status = ResultStatus.CLOSED, closedAt = CLOSED_AT))
                productionResultMapper.mergeProductionResult(result(nightShiftId, 960, 1920, 16, 1904))
                productionResultMapper.mergeProductionResult(
                    result(dayShiftId, 20, 40, 0, 40).copy(workOrderId = other.workOrderId, status = ResultStatus.CLOSED, closedAt = CLOSED_AT),
                )

                // when & then
                assertThat(productionResultMapper.sumClosedGoodQty(productionFixture.생산오더("S-LH"))).isEqualTo(98L)
            }

            @Test
            fun `마감된 실적이 없으면 null 이다`() {
                // given: 열린 실적만 있다
                productionResultMapper.mergeProductionResult(result(dayShiftId, 30, 60, 2, 58))

                // when & then
                assertThat(productionResultMapper.sumClosedGoodQty(productionFixture.생산오더("S-LH"))).isNull()
            }
        }
    }

    @Nested
    @DisplayName("sumGoodQty - 생산오더의 양품을 마감과 관계없이 더한다")
    inner class SumGoodQty {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그 생산오더의 작업지시들에서 마감된 것과 열린 것의 양품을 모두 더한다`() {
                // given: 마감된 양품 58 + 40, 열린 양품 1904
                productionResultMapper.mergeProductionResult(result(dayShiftId, 30, 60, 2, 58).copy(status = ResultStatus.CLOSED, closedAt = CLOSED_AT))
                productionResultMapper.mergeProductionResult(result(nightShiftId, 960, 1920, 16, 1904))
                productionResultMapper.mergeProductionResult(
                    result(dayShiftId, 20, 40, 0, 40).copy(workOrderId = other.workOrderId, status = ResultStatus.CLOSED, closedAt = CLOSED_AT),
                )

                // when & then
                assertThat(productionResultMapper.sumGoodQty(productionFixture.생산오더("S-LH"))).isEqualTo(2002L)
            }

            @Test
            fun `실적이 없으면 null 이다`() {
                // given: 실적이 없다

                // when & then
                assertThat(productionResultMapper.sumGoodQty(productionFixture.생산오더("S-LH"))).isNull()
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

    companion object {
        private val CLOSED_AT: LocalDateTime = LocalDateTime.of(2026, 11, 24, 18, 0)
    }

    private fun result(
        shiftId: Long,
        cycleCount: Long,
        producedQty: Long,
        defectQty: Long,
        goodQty: Long,
    ) = ProductionResult(workOrder.workOrderId, shiftId, cycleCount, producedQty, defectQty, goodQty, ResultStatus.OPEN, closedAt = null)
}
