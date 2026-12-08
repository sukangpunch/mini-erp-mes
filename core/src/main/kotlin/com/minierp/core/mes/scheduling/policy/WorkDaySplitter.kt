package com.minierp.core.mes.scheduling.policy

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.domain.WorkDay
import com.minierp.core.master.domain.WorkingDays
import com.minierp.core.mes.scheduling.dto.internal.WorkOrderSlotDto
import com.minierp.core.mes.scheduling.exception.SchedulingErrorCode.NO_SLOT_IN_WORK_CALENDAR
import java.math.BigDecimal
import java.time.Duration
import java.time.LocalDateTime

/** 지시 수량을 작업일마다의 작업지시로 나눈다. 작업일을 넘기는 작업지시를 만들지 않는다. */
object WorkDaySplitter {

    private const val MILLIS_PER_MINUTE = 60_000L

    /**
     * 가장 이른 시각부터 앞에서 채우고, 작업일이 끝나면 다음 근무일의 06시에 같은 금형과 설비로 이어 간다.
     * 셋업은 첫 작업지시의 앞에만 둔다. 달력의 끝까지 다 넣지 못하면 업무 예외를 던진다.
     *
     * @param plannedQty 지시 수량. 칸 수의 배수여야 한다
     */
    fun split(
        earliestStart: LocalDateTime,
        plannedQty: Long,
        cavityCount: Long,
        cycleTimeSec: BigDecimal,
        needsSetup: Boolean,
        setupMinutes: Long,
        workingDays: WorkingDays,
    ): List<WorkOrderSlotDto> {
        require(cavityCount >= 1) { "칸 수는 1 이상이어야 한다: $cavityCount" }
        require(plannedQty > 0 && plannedQty % cavityCount == 0L) { "지시 수량은 칸 수($cavityCount)의 배수여야 한다: $plannedQty" }
        // 사이클 타임은 소수 둘째 자리까지 있다. 밀리초로 바꾸면 정수로 계산할 수 있다
        val cycleMillis = cycleTimeSec.movePointRight(3).longValueExact()
        require(cycleMillis > 0) { "사이클 타임은 0보다 커야 한다: $cycleTimeSec" }

        var setupMillis = if (needsSetup) setupMinutes * MILLIS_PER_MINUTE else 0
        var remainingCycles = plannedQty / cavityCount
        var startAt = startOnWorkingDay(earliestStart, workingDays)

        val slots = mutableListOf<WorkOrderSlotDto>()
        while (remainingCycles > 0) {
            val workDate = WorkDay.dateOf(startAt)
            val productionMillis = Duration.between(startAt, WorkDay.endOf(workDate)).toMillis() - setupMillis
            val cycles = minOf(remainingCycles, productionMillis / cycleMillis)

            // 남은 시간이 셋업과 사이클 한 번에 못 미치면 그 작업일에는 작업지시를 만들지 않는다
            if (cycles > 0) {
                val endAt = startAt.plus(Duration.ofMillis(setupMillis + cycles * cycleMillis))
                slots += WorkOrderSlotDto(workDate, startAt, endAt, qty = cycles * cavityCount)
                remainingCycles -= cycles
                // 금형이 올라가 있으므로 이어지는 작업일에는 셋업이 없다
                setupMillis = 0
            }

            if (remainingCycles > 0) {
                startAt = WorkDay.startOf(workingDays.nextAfter(workDate) ?: throw BusinessException(NO_SLOT_IN_WORK_CALENDAR))
            }
        }

        return slots
    }

    // 시작 시각이 쉬는 날의 작업일에 걸리면 그 뒤의 첫 근무일의 06시로 옮긴다
    private fun startOnWorkingDay(
        earliestStart: LocalDateTime,
        workingDays: WorkingDays,
    ): LocalDateTime {
        val workDate = WorkDay.dateOf(earliestStart)
        val firstWorkingDate = workingDays.firstOnOrAfter(workDate) ?: throw BusinessException(NO_SLOT_IN_WORK_CALENDAR)

        return if (firstWorkingDate == workDate) earliestStart else WorkDay.startOf(firstWorkingDate)
    }
}
