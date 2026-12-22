package com.minierp.core.mes.workorder.policy

import com.minierp.core.master.domain.WorkDay
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.dto.internal.MoveSlotDto
import com.minierp.core.mes.workorder.dto.internal.PrecedingWorkDto
import java.math.BigDecimal
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

/** 옮긴 작업지시를 옮겨 간 설비의 그 작업일 마지막 작업 뒤에 붙인다(WOC-02). 시각은 core 가 정하고 에이전트는 정하지 않는다. */
object MoveSlotCalculator {

    private const val MILLIS_PER_MINUTE = 60_000L

    fun slotOf(
        workDate: LocalDate,
        moldId: Long,
        preceding: PrecedingWorkDto?,
        running: PrecedingWorkDto?,
        now: LocalDateTime,
        plannedQty: Long,
        cavityCount: Long,
        cycleTimeSec: BigDecimal,
        setupMinutes: Long,
    ): MoveSlotDto {
        // 그날 앞의 작업이 없으면 작업일의 시작이다. 오늘이면 지금보다 앞에서 시작하지 않는다(WOC-08)
        val afterPreceding = if (preceding?.workDate == workDate) endOf(preceding, running, now) else WorkDay.startOf(workDate)
        val startAt = maxOf(afterPreceding, now)

        // 앞의 작업이 같은 금형이면 금형이 올라가 있어 셋업이 없다
        val needsSetup = preceding?.moldId != moldId
        val setupMillis = if (needsSetup) setupMinutes * MILLIS_PER_MINUTE else 0
        val endAt = startAt.plus(Duration.ofMillis(setupMillis + millisToMake(plannedQty, cavityCount, cycleTimeSec)))

        return MoveSlotDto(startAt, endAt, needsSetup, fitsInWorkDay = !endAt.isAfter(WorkDay.endOf(workDate)))
    }

    // 앞 작업이 돌고 있으면 그 끝을 어림하고, 기다리는 작업이면 그날 늦게 도는 작업이 늦은 만큼 밀린다(WOC-12)
    private fun endOf(
        preceding: PrecedingWorkDto,
        running: PrecedingWorkDto?,
        now: LocalDateTime,
    ): LocalDateTime {
        if (preceding.status == WorkOrderStatus.RUNNING) return estimatedEndOf(preceding, now)
        // 다 만들고 마감을 기다리는 작업(성형품이 모자란 조립)은 설비를 붙잡지 않는다
        if (running?.workDate != preceding.workDate || running.remainingQty == 0L) return preceding.plannedEndAt
        return preceding.plannedEndAt.plus(Duration.between(running.plannedEndAt, estimatedEndOf(running, now)))
    }

    // 계획한 끝을 넘겨 아직 돌면 지금 + 남은 양을 찍는 시간으로 어림한다
    private fun estimatedEndOf(
        running: PrecedingWorkDto,
        now: LocalDateTime,
    ): LocalDateTime {
        if (!running.plannedEndAt.isBefore(now)) return running.plannedEndAt
        return now.plus(Duration.ofMillis(millisToMake(running.remainingQty, running.cavityCount, running.stdCycleTimeSec)))
    }

    // 사이클 수 = 수량 ÷ 칸 수(올림). 사이클 타임은 소수 둘째 자리까지라 밀리초로 바꾸면 정수다
    private fun millisToMake(
        qty: Long,
        cavityCount: Long,
        cycleTimeSec: BigDecimal,
    ): Long = Math.ceilDiv(qty, cavityCount) * cycleTimeSec.movePointRight(3).longValueExact()
}
