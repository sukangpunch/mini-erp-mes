package com.minierp.core.mes.collector.facade

import com.minierp.core.mes.collector.dto.internal.ChargeMessageDto
import com.minierp.core.mes.collector.dto.internal.CycleMessageDto
import com.minierp.core.mes.collector.dto.internal.CycleValuesDto
import com.minierp.core.mes.collector.dto.internal.StatusMessageDto
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.master.fixture.MasterFixtureMapper
import com.minierp.core.mes.material.fixture.MaterialFixture
import com.minierp.core.mes.production.domain.CycleLog
import com.minierp.core.mes.production.domain.EquipmentStatus
import com.minierp.core.mes.production.fixture.ProductionFixture
import com.minierp.core.mes.production.fixture.WorkOrderRef
import com.minierp.core.mes.production.fixture.WorkOrderSeed
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDateTime
import kotlin.random.Random

/**
 * 수집기의 멱등성을 무작위 입력으로 실제 Oracle 에서 확인한다. 고른 예는 CollectorFacadeTest 에 있다.
 * 한 설비의 사이클과 상태 묶음을 아무렇게나 섞고 일부를 두 번씩 넣어도, 마지막 기록은 순번대로 한 번씩 넣은 것과 같아야 한다.
 * 실패하면 kotest 가 그 시드를 알려 준다. 시드를 PropTestConfig(seed = …) 에 넣으면 같은 입력이 다시 나온다.
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
class CollectorFacadePropertyTest {

    @Autowired
    lateinit var collectorFacade: CollectorFacade

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var masterFixtureMapper: MasterFixtureMapper

    @Autowired
    lateinit var productionFixture: ProductionFixture

    @Autowired
    lateinit var workOrderSeed: WorkOrderSeed

    @Autowired
    lateinit var materialFixture: MaterialFixture

    private lateinit var workOrder: WorkOrderRef
    private var workOrderNo: String = ""

    @BeforeEach
    fun `설비 eq03 과 작업지시를 넣는다`() {
        workOrder = workOrderSeed.사출_작업지시_둘().first
        workOrderNo = "WO-20261124-${workOrder.workOrderId}"
    }

    @AfterEach
    fun `넣은 것을 지운다`() {
        masterFixture.계획과_기준정보를_지운다()
    }

    @Nested
    @DisplayName("recordCycle, recordStatus - 사건을 적는다")
    inner class Record {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            // JUnit 은 값을 돌려주는 테스트를 조용히 건너뛰므로 Unit 을 돌려주게 못 박는다
            fun `섞고 일부를 두 번 넣어도 사이클은 순번마다 한 줄이고 상태의 끝은 순번이 바로 뒤인 상태의 시작이다`(): Unit = runBlocking {
                // given: 시드마다 순번이 군데군데 빈 사이클과 상태 묶음을 만든다. 넣는 순서와 두 번 넣을 것은 시드가 정한다
                var shuffledCount = 0
                var duplicatedCount = 0

                checkAll(PropTestConfig(iterations = ITERATIONS), Arb.long()) { seed ->
                    masterFixtureMapper.deleteCycleLogs()
                    masterFixtureMapper.deleteEquipmentStatusLogs()
                    val batch = batch(Random(seed))
                    if (batch.arrivals != batch.arrivals.sortedBy { it.order }) shuffledCount++
                    if (batch.arrivals.size > batch.arrivals.distinct().size) duplicatedCount++

                    // when
                    batch.arrivals.forEach {
                        when (val message = it.message) {
                            is CycleMessageDto -> collectorFacade.recordCycle(message)
                            is StatusMessageDto -> collectorFacade.recordStatus(message)
                            else -> error("모르는 메시지: $message")
                        }
                    }

                    // then
                    assertThat(productionFixture.사이클_기록(workOrder.equipmentId).map(::cycleRow))
                        .isEqualTo(batch.cycles.map(::expectedCycleRow))
                    assertThat(productionFixture.상태_기록(workOrder.equipmentId).map { StatusRow(it.statusSeq, it.status, it.startedAt, it.endedAt, it.reason) })
                        .isEqualTo(expectedStatuses(batch.statuses))
                }

                // then: 무작위 입력이 섞인 순서와 두 번 온 것을 실제로 지나갔다
                assertThat(shuffledCount).isGreaterThan(ITERATIONS / 2)
                assertThat(duplicatedCount).isGreaterThan(ITERATIONS / 2)
            }

            @Test
            // JUnit 은 값을 돌려주는 테스트를 조용히 건너뛰므로 Unit 을 돌려주게 못 박는다
            fun `두 설비의 투입을 섞고 일부를 두 번 넣어도 투입은 설비와 순번마다 한 줄이고 LOT 는 번호마다 한 줄이다`(): Unit = runBlocking {
                // given: 시드마다 두 설비가 LOT 셋 가운데서 고른 투입 묶음을 만든다. 넣는 순서와 두 번 넣을 것은 시드가 정한다
                masterFixture.원자재(RESIN)
                val otherEquipmentId = masterFixture.사출기(OTHER_EQUIPMENT)
                val equipmentIds = mapOf(EQUIPMENT to workOrder.equipmentId, OTHER_EQUIPMENT to otherEquipmentId)
                var shuffledCount = 0
                var duplicatedCount = 0

                checkAll(PropTestConfig(iterations = ITERATIONS), Arb.long()) { seed ->
                    masterFixtureMapper.deleteMaterialCharges()
                    masterFixtureMapper.deleteMaterialLots()
                    val random = Random(seed)
                    val charges = listOf(EQUIPMENT, OTHER_EQUIPMENT).flatMap { equipment -> seqs(random).map { charge(equipment, it, random) } }
                    val inOrder = charges.mapIndexed { index, message -> Arrival(index, message) }
                    val arrivals = (inOrder + inOrder.filter { random.nextInt(DUPLICATE_ONE_IN) == 0 }).shuffled(random)
                    if (arrivals != arrivals.sortedBy { it.order }) shuffledCount++
                    if (arrivals.size > arrivals.distinct().size) duplicatedCount++

                    // when
                    arrivals.forEach { collectorFacade.recordCharge(it.message as ChargeMessageDto) }

                    // then
                    assertThat(materialFixture.투입들().map { ChargeKey(it.equipmentId, it.chargeSeq, it.lotNo, it.qty.stripTrailingZeros(), it.chargedAt) })
                        .containsExactlyInAnyOrderElementsOf(
                            charges.map { ChargeKey(equipmentIds.getValue(it.equipment), it.seq, it.lot, it.kg.stripTrailingZeros(), it.at) },
                        )
                    assertThat(materialFixture.LOT들().map { it.lotNo }).containsExactlyElementsOf(charges.map { it.lot }.distinct().sorted())
                }

                // then: 무작위 입력이 섞인 순서와 두 번 온 것을 실제로 지나갔다
                assertThat(shuffledCount).isGreaterThan(ITERATIONS / 2)
                assertThat(duplicatedCount).isGreaterThan(ITERATIONS / 2)
            }
        }
    }

    // 양은 소수 셋째 자리까지라 칸(NUMBER(12,3))에서 반올림되지 않는다
    private fun charge(
        equipment: String,
        seq: Long,
        random: Random,
    ) = ChargeMessageDto(
        equipment, seq, LocalDateTime.of(2026, 11, 24, 6, 0).plusMinutes(seq), RESIN, LOTS.random(random),
        BigDecimal.valueOf(random.nextLong(1_000, 30_000), 3),
    )

    private fun batch(random: Random): Batch {
        val start = LocalDateTime.of(2026, 11, 24, 6, 0)
        val cycles = seqs(random).mapIndexed { index, seq -> cycle(seq, start.plusSeconds(index * CYCLE_SEC), random) }
        var startedAt = start
        val statuses = seqs(random).map { seq ->
            startedAt = startedAt.plusMinutes(random.nextLong(1, MAX_STATUS_MINUTES))
            val status = EquipmentStatus.entries.random(random)
            StatusMessageDto(EQUIPMENT, seq, startedAt, status, if (status == EquipmentStatus.DOWN) "히터 단선" else null)
        }

        val inOrder = (cycles + statuses).mapIndexed { index, message -> Arrival(index, message) }
        val again = inOrder.filter { random.nextInt(DUPLICATE_ONE_IN) == 0 }
        return Batch(cycles, statuses, (inOrder + again).shuffled(random))
    }

    // 1 부터 30 사이에서 고른 순번. 군데군데 비어 있다(COL-05)
    private fun seqs(random: Random): List<Long> = (1L..MAX_SEQ).shuffled(random).take(random.nextInt(1, MAX_COUNT + 1)).sorted()

    // 공정값은 칸마다 다른 범위에서 소수 셋째 자리까지 골라, 칸이 뒤바뀌거나 반올림이 틀리면 드러나게 한다
    private fun cycle(
        seq: Long,
        at: LocalDateTime,
        random: Random,
    ): CycleMessageDto {
        val values = CycleValuesDto(
            value(random, 200), value(random, 40), value(random, 60), value(random, 100),
            value(random, 30), value(random, 1), value(random, 5),
        )
        return CycleMessageDto(EQUIPMENT, seq, at, workOrderNo, random.nextLong(MIN_CYCLE_TIME_MS, MAX_CYCLE_TIME_MS), values)
    }

    private fun value(
        random: Random,
        base: Int,
    ): BigDecimal = BigDecimal.valueOf(base * 1_000L + random.nextLong(0, 10_000), 3)

    // 저장된 값은 칸의 자릿수(소수 둘째 자리)로 반올림되어 있다. 자릿수 표기의 차이(42.3 과 42.30)는 보지 않는다
    private fun cycleRow(cycle: CycleLog): List<Any?> = listOf(
        cycle.cycleSeq, cycle.occurredAt, cycle.cycleTimeSec, cycle.barrelTemp, cycle.moldTemp, cycle.hopperTemp,
        cycle.injectionPressure, cycle.injectionSpeed, cycle.fillingTimeSec, cycle.cushion,
    ).map { if (it is BigDecimal) it.stripTrailingZeros() else it }

    private fun expectedCycleRow(message: CycleMessageDto): List<Any?> {
        val values = checkNotNull(message.values)
        return listOf(
            message.seq, message.at, BigDecimal.valueOf(message.cycleTimeMs, 3), values.barrelTemp, values.moldTemp, values.hopperTemp,
            values.injectionPressure, values.injectionSpeed, values.fillingTimeSec, values.cushion,
        ).map { if (it is BigDecimal) it.setScale(COLUMN_SCALE, RoundingMode.HALF_UP).stripTrailingZeros() else it }
    }

    // 순번대로 한 번씩 넣었을 때의 기록: 끝은 순번이 바로 뒤인 상태의 시작이고, 마지막 상태는 끝이 비어 있다
    private fun expectedStatuses(statuses: List<StatusMessageDto>): List<StatusRow> = statuses.mapIndexed { index, it ->
        StatusRow(it.seq, it.status, it.at, statuses.getOrNull(index + 1)?.at, it.reason)
    }

    private data class Arrival(
        val order: Int,
        val message: Any,
    )

    private data class Batch(
        val cycles: List<CycleMessageDto>,
        val statuses: List<StatusMessageDto>,
        val arrivals: List<Arrival>,
    )

    private data class ChargeKey(
        val equipmentId: Long,
        val seq: Long,
        val lotNo: String,
        val qty: BigDecimal,
        val chargedAt: LocalDateTime,
    )

    private data class StatusRow(
        val seq: Long,
        val status: EquipmentStatus,
        val startedAt: LocalDateTime,
        val endedAt: LocalDateTime?,
        val reason: String?,
    )

    companion object {
        private const val ITERATIONS = 40
        private const val EQUIPMENT = "eq03"
        private const val OTHER_EQUIPMENT = "eq07"
        private const val RESIN = "R-ASA"
        private val LOTS = listOf("LOT-R-ASA-000001", "LOT-R-ASA-000002", "LOT-R-ASA-000003")
        private const val MAX_SEQ = 30L
        private const val MAX_COUNT = 8
        private const val MAX_STATUS_MINUTES = 30L
        private const val CYCLE_SEC = 45L
        private const val MIN_CYCLE_TIME_MS = 30_000L
        private const val MAX_CYCLE_TIME_MS = 60_000L
        private const val COLUMN_SCALE = 2
        private const val DUPLICATE_ONE_IN = 3
    }
}
