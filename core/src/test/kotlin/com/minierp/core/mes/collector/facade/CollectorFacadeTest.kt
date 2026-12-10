package com.minierp.core.mes.collector.facade

import com.minierp.core.mes.collector.dto.internal.CycleMessageDto
import com.minierp.core.mes.collector.dto.internal.CycleValuesDto
import com.minierp.core.mes.collector.dto.internal.StatusMessageDto
import com.minierp.core.mes.collector.exception.CollectorErrorCode.SEQ_CONFLICT
import com.minierp.core.mes.collector.exception.CollectorErrorCode.UNKNOWN_EQUIPMENT
import com.minierp.core.mes.collector.exception.CollectorErrorCode.UNKNOWN_WORK_ORDER
import com.minierp.core.erp.stock.fixture.StockFixture
import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.production.domain.EquipmentStatus
import com.minierp.core.mes.production.domain.RecordOutcome
import com.minierp.core.mes.production.facade.ProductionResultFacade
import com.minierp.core.mes.production.fixture.ProductionFixture
import com.minierp.core.mes.production.fixture.WorkOrderRef
import com.minierp.core.mes.production.fixture.WorkOrderSeed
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
import java.math.BigDecimal
import java.time.LocalDateTime

/**
 * 수집기의 시나리오(docs/domain/scenarios/collector.md)를 실제 Oracle 에서 확인한다. 대기열을 거치지 않고 입구를 직접 부른다.
 * 서비스가 커밋하는 것을 보려고 롤백으로 감싸지 않고, 끝난 뒤에 지운다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest
class CollectorFacadeTest {

    @Autowired
    lateinit var collectorFacade: CollectorFacade

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var productionFixture: ProductionFixture

    @Autowired
    lateinit var workOrderSeed: WorkOrderSeed

    @Autowired
    lateinit var productionResultFacade: ProductionResultFacade

    @Autowired
    lateinit var stockFixture: StockFixture

    private lateinit var workOrder: WorkOrderRef
    private var workOrderNo: String = ""
    private var otherWorkOrderNo: String = ""

    @BeforeEach
    fun `설비 eq03 과 작업지시 둘을 넣는다`() {
        val workOrders = workOrderSeed.사출_작업지시_둘()
        workOrder = workOrders.first
        workOrderNo = "WO-20261124-${workOrders.first.workOrderId}"
        otherWorkOrderNo = "WO-20261124-${workOrders.second.workOrderId}"
    }

    @AfterEach
    fun `넣은 것을 지운다`() {
        masterFixture.계획과_기준정보를_지운다()
    }

    @Nested
    @DisplayName("recordCycle - 사이클 하나를 적는다")
    inner class RecordCycle {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `마감한 작업지시에 늦게 온 사이클은 실적을 다시 세고 재고에 차이만큼 정정 이동을 남긴다 (CNF-07-1)`() {
                // given: 104개 지시(캐비티 2)를 52사이클로 다 찍어 마감해 재고에 104개가 들어갔다
                masterFixture.교대()
                (1L..52L).forEach { collectorFacade.recordCycle(cycle(it, at(6, 0, 0).plusMinutes(it), workOrderNo)) }
                productionResultFacade.recalculate(workOrder.workOrderId, now = at(7, 0, 0))

                // when: 마감 뒤에 06:52:30 에 찍힌 사이클 하나가 들어온다
                val outcome = collectorFacade.recordCycle(cycle(53, at(6, 52, 30), workOrderNo))

                // then: 마감한 104를 덮어쓰지 않고 +2 의 정정 이동을 남긴다
                assertThat(outcome).isEqualTo(RecordOutcome.RECORDED)
                assertThat(productionFixture.실적들()).extracting("producedQty", "status").containsExactly(tuple(106L, "CLOSED"))
                assertThat(stockFixture.이동들()).extracting("movementType", "qty")
                    .containsExactly(tuple("PRODUCTION", 104L), tuple("ADJUSTMENT", 2L))
            }

            @Test
            fun `처음 온 사이클은 설비와 작업지시를 DB 의 번호로 바꾸고 사이클 타임을 초로 바꿔 적는다`() {
                // given: 설비와 작업지시는 @BeforeEach 에서 넣는다

                // when
                val outcome = collectorFacade.recordCycle(cycle(1201, at(14, 5, 10), workOrderNo))

                // then
                assertThat(outcome).isEqualTo(RecordOutcome.RECORDED)
                val logs = productionFixture.사이클_기록(workOrder.equipmentId)
                assertThat(logs).extracting("cycleSeq", "workOrderId", "occurredAt").containsExactly(tuple(1201L, workOrder.workOrderId, at(14, 5, 10)))
                assertThat(logs.single().cycleTimeSec).isEqualByComparingTo("42.30")
                assertThat(logs.single().fillingTimeSec).isEqualByComparingTo("4.41")
            }

            @Test
            fun `같은 사이클이 같은 내용으로 다시 오면 버리고 한 줄만 남긴다`() {
                // given: COL-01
                collectorFacade.recordCycle(cycle(1201, at(14, 5, 10), workOrderNo))

                // when
                val outcome = collectorFacade.recordCycle(cycle(1201, at(14, 5, 10), workOrderNo))

                // then
                assertThat(outcome).isEqualTo(RecordOutcome.DUPLICATE)
                assertThat(productionFixture.사이클_기록(workOrder.equipmentId)).hasSize(1)
            }

            @Test
            fun `순번이 비어도 기다리지 않고 받고 빠진 것이 나중에 오면 그때 넣는다`() {
                // given: COL-05
                collectorFacade.recordCycle(cycle(1201, at(14, 5, 10), workOrderNo))

                // when
                collectorFacade.recordCycle(cycle(1203, at(14, 6, 34), workOrderNo))
                val afterGap = productionFixture.사이클_기록(workOrder.equipmentId).map { it.cycleSeq }
                collectorFacade.recordCycle(cycle(1202, at(14, 5, 52), workOrderNo))

                // then
                assertThat(afterGap).containsExactly(1201L, 1203L)
                assertThat(productionFixture.사이클_기록(workOrder.equipmentId).map { it.cycleSeq }).containsExactly(1201L, 1202L, 1203L)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `같은 순번에 다른 내용이 오면 먼저 적은 줄을 두고 SEQ_CONFLICT 로 거절한다`() {
                // given: COL-02. 시뮬레이터가 순번을 처음부터 다시 센 것처럼 다음 날 다른 작업지시로 온다
                collectorFacade.recordCycle(cycle(1201, at(14, 5, 10), workOrderNo))

                // when & then
                assertThatThrownBy { collectorFacade.recordCycle(cycle(1201, LocalDateTime.of(2026, 11, 25, 9, 0), otherWorkOrderNo)) }
                    .isInstanceOfSatisfying(BusinessException::class.java) { assertThat(it.errorCode).isEqualTo(SEQ_CONFLICT) }
                assertThat(productionFixture.사이클_기록(workOrder.equipmentId))
                    .extracting("occurredAt", "workOrderId").containsExactly(tuple(at(14, 5, 10), workOrder.workOrderId))
            }

            @Test
            fun `DB 에 없는 작업지시를 가리키면 적지 않고 UNKNOWN_WORK_ORDER 로 거절한다`() {
                // given: COL-04
                // when & then
                assertThatThrownBy { collectorFacade.recordCycle(cycle(1202, at(14, 5, 52), "WO-99")) }
                    .isInstanceOfSatisfying(BusinessException::class.java) { assertThat(it.errorCode).isEqualTo(UNKNOWN_WORK_ORDER) }
                assertThat(productionFixture.사이클_기록(workOrder.equipmentId)).isEmpty()
            }

            @Test
            fun `다른 설비에 잡힌 작업지시를 가리키면 적지 않고 UNKNOWN_WORK_ORDER 로 거절한다`() {
                // given: COL-04. 작업지시는 eq03 에 잡혀 있고 eq04 가 그 번호로 찍었다
                val otherEquipmentId = masterFixture.사출기("eq04")

                // when & then
                assertThatThrownBy { collectorFacade.recordCycle(cycle(501, at(14, 5, 52), workOrderNo, equipment = "eq04")) }
                    .isInstanceOfSatisfying(BusinessException::class.java) { assertThat(it.errorCode).isEqualTo(UNKNOWN_WORK_ORDER) }
                assertThat(productionFixture.사이클_기록(otherEquipmentId)).isEmpty()
            }

            @Test
            fun `DB 에 없는 설비를 가리키면 적지 않고 UNKNOWN_EQUIPMENT 로 거절한다`() {
                // given: COL-04
                // when & then
                assertThatThrownBy { collectorFacade.recordCycle(cycle(1202, at(14, 5, 52), workOrderNo, equipment = "eq99")) }
                    .isInstanceOfSatisfying(BusinessException::class.java) { assertThat(it.errorCode).isEqualTo(UNKNOWN_EQUIPMENT) }
                assertThat(productionFixture.사이클_기록(workOrder.equipmentId)).isEmpty()
            }
        }
    }

    @Nested
    @DisplayName("recordStatus - 설비 상태 하나를 적는다")
    inner class RecordStatus {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `순서대로 오면 앞 상태의 끝이 다음 상태의 시작이 되고 마지막 상태는 끝이 비어 있으며 작업지시도 비어 있다`() {
                // given: COL-03, COL-06
                // when
                listOf(가동_87(), 고장_88(), 가동_89()).forEach { collectorFacade.recordStatus(it) }

                // then
                assertThat(productionFixture.상태_기록(workOrder.equipmentId))
                    .extracting("statusSeq", "status", "startedAt", "endedAt", "reason", "workOrderId")
                    .containsExactly(
                        tuple(87L, EquipmentStatus.RUNNING, at(14, 0, 0), at(14, 20, 0), null, null),
                        tuple(88L, EquipmentStatus.DOWN, at(14, 20, 0), at(14, 35, 0), "히터 단선", null),
                        tuple(89L, EquipmentStatus.RUNNING, at(14, 35, 0), null, null, null),
                    )
            }

            @Test
            fun `뒤의 상태가 먼저 오면 앞 상태가 잠깐 길어졌다가 빠진 상태가 오면 순서대로 온 것과 같아진다`() {
                // given: COL-03
                collectorFacade.recordStatus(가동_87())

                // when
                collectorFacade.recordStatus(가동_89())
                val beforeLate = productionFixture.상태_기록(workOrder.equipmentId).map { it.statusSeq to it.endedAt }
                collectorFacade.recordStatus(고장_88())

                // then
                assertThat(beforeLate).containsExactly(87L to at(14, 35, 0), 89L to null)
                assertThat(productionFixture.상태_기록(workOrder.equipmentId).map { it.statusSeq to it.endedAt })
                    .containsExactly(87L to at(14, 20, 0), 88L to at(14, 35, 0), 89L to null)
            }

            @Test
            fun `같은 상태가 같은 내용으로 다시 오면 버리고 한 줄만 남긴다`() {
                // given: COL-01
                collectorFacade.recordStatus(가동_87())
                collectorFacade.recordStatus(고장_88())

                // when
                val outcome = collectorFacade.recordStatus(고장_88())

                // then
                assertThat(outcome).isEqualTo(RecordOutcome.DUPLICATE)
                assertThat(productionFixture.상태_기록(workOrder.equipmentId).map { it.statusSeq }).containsExactly(87L, 88L)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `같은 순번에 다른 상태가 오면 먼저 적은 줄을 두고 SEQ_CONFLICT 로 거절한다`() {
                // given: COL-02 를 상태에도 쓴다
                collectorFacade.recordStatus(고장_88())

                // when & then
                assertThatThrownBy { collectorFacade.recordStatus(status(88, at(14, 20, 0), EquipmentStatus.SETUP, null)) }
                    .isInstanceOfSatisfying(BusinessException::class.java) { assertThat(it.errorCode).isEqualTo(SEQ_CONFLICT) }
                assertThat(productionFixture.상태_기록(workOrder.equipmentId).map { it.status }).containsExactly(EquipmentStatus.DOWN)
            }

            @Test
            fun `DB 에 없는 설비의 상태는 적지 않고 UNKNOWN_EQUIPMENT 로 거절한다`() {
                // given: COL-04
                // when & then
                assertThatThrownBy { collectorFacade.recordStatus(status(88, at(14, 20, 0), EquipmentStatus.DOWN, "히터 단선", equipment = "eq99")) }
                    .isInstanceOfSatisfying(BusinessException::class.java) { assertThat(it.errorCode).isEqualTo(UNKNOWN_EQUIPMENT) }
                assertThat(productionFixture.상태_기록(workOrder.equipmentId)).isEmpty()
            }
        }
    }

    private fun 가동_87() = status(87, at(14, 0, 0), EquipmentStatus.RUNNING, null)

    private fun 고장_88() = status(88, at(14, 20, 0), EquipmentStatus.DOWN, "히터 단선")

    private fun 가동_89() = status(89, at(14, 35, 0), EquipmentStatus.RUNNING, null)

    companion object {
        private const val EQUIPMENT = "eq03"

        private fun at(
            hour: Int,
            minute: Int,
            second: Int,
        ): LocalDateTime = LocalDateTime.of(2026, 11, 24, hour, minute, second)

        private fun cycle(
            seq: Long,
            at: LocalDateTime,
            workOrderNo: String,
            equipment: String = EQUIPMENT,
        ) = CycleMessageDto(
            equipment, seq, at, workOrderNo, 42_300,
            CycleValuesDto(
                BigDecimal("250.4"), BigDecimal("60.2"), BigDecimal("80.1"), BigDecimal("140.3"),
                BigDecimal("55.0"), BigDecimal("4.413"), BigDecimal("8.0"),
            ),
        )

        private fun status(
            seq: Long,
            at: LocalDateTime,
            status: EquipmentStatus,
            reason: String?,
            equipment: String = EQUIPMENT,
        ) = StatusMessageDto(equipment, seq, at, status, reason)
    }
}
