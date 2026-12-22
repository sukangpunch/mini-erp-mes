package com.minierp.core.mes.workorder.policy

import com.minierp.core.master.domain.WorkDay
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.dto.internal.PrecedingWorkDto
import io.kotest.common.ExperimentalKotest
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.long
import io.kotest.property.arbitrary.orNull
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 어떤 앞 작업과 지금에서도 옮긴 자리가 지켜야 하는 규칙을 무작위로 확인한다(WOC-02, WOC-08, WOC-12).
 * 실패하면 kotest 가 그 시드를 알려 준다. 시드를 PropTestConfig(seed = …) 에 넣으면 같은 입력이 다시 나온다.
 */
class MoveSlotCalculatorPropertyTest {

    @Nested
    @DisplayName("slotOf - 옮긴 작업지시의 자리를 정한다")
    inner class SlotOf {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `시작은 지금과 작업일의 시작과 같은 날 앞 작업의 계획한 끝보다 앞서지 않는다`() = runBlocking {
                checkAll(ITERATIONS, inputs) { input ->
                    // given: 무작위의 앞 작업과 지금

                    // when
                    val slot = input.slot()

                    // then
                    assertThat(slot.startAt).isAfterOrEqualTo(input.now).isAfterOrEqualTo(WorkDay.startOf(WORK_DATE))
                    if (input.preceding?.workDate == WORK_DATE) assertThat(slot.startAt).isAfterOrEqualTo(input.preceding.plannedEndAt)
                }
                Unit
            }

            @Test
            fun `끝은 시작에 셋업과 찍는 시간을 더한 것이고 작업일 안에 드는지는 그 끝으로 정한다`() = runBlocking {
                checkAll(ITERATIONS, inputs) { input ->
                    // given: 셋업은 앞 작업의 금형이 다를 때만 든다
                    val needsSetup = input.preceding?.moldId != MOLD
                    val cycles = Math.ceilDiv(input.plannedQty, input.cavityCount)
                    val making = Duration.ofMillis(cycles * input.cycleTimeSec.movePointRight(3).longValueExact())
                    val setup = if (needsSetup) Duration.ofMinutes(input.setupMinutes) else Duration.ZERO

                    // when
                    val slot = input.slot()

                    // then
                    assertThat(slot.needsSetup).isEqualTo(needsSetup)
                    assertThat(Duration.between(slot.startAt, slot.endAt)).isEqualTo(setup + making)
                    assertThat(slot.fitsInWorkDay).isEqualTo(!slot.endAt.isAfter(WorkDay.endOf(WORK_DATE)))
                }
                Unit
            }

            @Test
            @OptIn(ExperimentalKotest::class)
            fun `무작위 입력이 결과가 갈리는 경우를 모두 지나간다`() {
                // given: 위의 속성들이 쉬운 입력만 보고 통과하지 않았는지 본다. 같은 입력이 나오게 시드를 고정한다
                val seen = mutableMapOf<String, Int>()

                // when
                runBlocking {
                    checkAll(ITERATIONS, PropTestConfig(seed = COVERAGE_SEED), inputs) { input ->
                        cases(input).forEach { seen.merge(it, 1, Int::plus) }
                    }
                }

                // then: 경우마다 적어도 1% 는 나온다
                assertThat(seen.keys).containsExactlyInAnyOrderElementsOf(CASES)
                assertThat(seen.values).allSatisfy { assertThat(it).isGreaterThanOrEqualTo(ITERATIONS / 100) }
            }
        }
    }

    // 입력이 어느 경우에 드는지 입력만으로 가른다. 계산의 결과로 가르면 계산이 틀려도 경우를 맞게 센 것처럼 보인다
    private fun cases(input: SlotInput): List<String> {
        val preceding = input.preceding
        return buildList {
            add(
                when {
                    preceding == null -> "앞 작업 없음"
                    preceding.workDate != WORK_DATE -> "앞 작업이 다른 날"
                    preceding.status == WorkOrderStatus.RUNNING && preceding.plannedEndAt.isBefore(input.now) -> "늦게 도는 앞 작업"
                    input.running?.workDate == WORK_DATE && input.running.plannedEndAt.isBefore(input.now) && input.running.remainingQty > 0 ->
                        "늦게 도는 작업 뒤에 기다림"
                    else -> "같은 날 앞 작업"
                },
            )
            add(if (preceding?.moldId == MOLD) "같은 금형" else "다른 금형")
            add(if (input.now.isAfter(WorkDay.startOf(WORK_DATE))) "작업일 중에 옮김" else "작업일 전에 옮김")
        }
    }

    private data class SlotInput(
        val preceding: PrecedingWorkDto?,
        val running: PrecedingWorkDto?,
        val now: LocalDateTime,
        val plannedQty: Long,
        val cavityCount: Long,
        val cycleTimeSec: BigDecimal,
        val setupMinutes: Long,
    ) {
        fun slot() = MoveSlotCalculator.slotOf(WORK_DATE, MOLD, preceding, running, now, plannedQty, cavityCount, cycleTimeSec, setupMinutes)
    }

    companion object {
        private const val ITERATIONS = 500
        private const val COVERAGE_SEED = 20261222L
        private const val MOLD = 1L
        private const val OTHER_MOLD = 2L
        private val WORK_DATE: LocalDate = LocalDate.of(2026, 11, 24)
        private val CASES = listOf("앞 작업 없음", "앞 작업이 다른 날", "늦게 도는 앞 작업", "늦게 도는 작업 뒤에 기다림", "같은 날 앞 작업", "같은 금형", "다른 금형", "작업일 중에 옮김", "작업일 전에 옮김")

        // 사이클 타임은 소수 둘째 자리까지다
        private val cycleTimes = Arb.long(1_000L..6_000L).let { cents -> arbitrary { BigDecimal.valueOf(cents.bind(), 2) } }

        // 앞 작업과 도는 작업은 그 작업일이나 전날의 06:00 부터 하루 안에 끝난다
        private fun precedingsOf(vararg statuses: WorkOrderStatus) = arbitrary {
            val workDate = Arb.element(WORK_DATE, WORK_DATE.minusDays(1)).bind()
            PrecedingWorkDto(
                moldId = Arb.element(MOLD, OTHER_MOLD).bind(),
                workDate = workDate,
                plannedEndAt = WorkDay.startOf(workDate).plusMinutes(Arb.long(1L..1_440L).bind()),
                status = Arb.element(statuses.toList()).bind(),
                remainingQty = Arb.long(0L..2_000L).bind(),
                cavityCount = Arb.long(1L..4L).bind(),
                stdCycleTimeSec = cycleTimes.bind(),
            )
        }

        // 지금은 작업일의 시작 열 시간 전부터 작업일 끝까지
        private val inputs = arbitrary {
            SlotInput(
                preceding = precedingsOf(WorkOrderStatus.RELEASED, WorkOrderStatus.RUNNING).orNull(0.2).bind(),
                running = precedingsOf(WorkOrderStatus.RUNNING).orNull(0.3).bind(),
                now = WorkDay.startOf(WORK_DATE).plusMinutes(Arb.long(-600L..1_440L).bind()),
                plannedQty = Arb.long(1L..3_000L).bind(),
                cavityCount = Arb.long(1L..4L).bind(),
                cycleTimeSec = cycleTimes.bind(),
                setupMinutes = Arb.long(0L..120L).bind(),
            )
        }
    }
}
