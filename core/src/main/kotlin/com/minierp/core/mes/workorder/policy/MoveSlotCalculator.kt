package com.minierp.core.mes.workorder.policy

import com.minierp.core.master.domain.WorkDay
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
        now: LocalDateTime,
        plannedQty: Long,
        cavityCount: Long,
        cycleTimeSec: BigDecimal,
        setupMinutes: Long,
    ): MoveSlotDto {
        // 그날 앞의 작업이 없으면 작업일의 시작이다. 오늘이면 지금보다 앞에서 시작하지 않는다(WOC-08)
        val afterPreceding = if (preceding?.workDate == workDate) preceding.plannedEndAt else WorkDay.startOf(workDate)
        val startAt = maxOf(afterPreceding, now)

        // 앞의 작업이 같은 금형이면 금형이 올라가 있어 셋업이 없다
        val needsSetup = preceding?.moldId != moldId
        val setupMillis = if (needsSetup) setupMinutes * MILLIS_PER_MINUTE else 0
        // 사이클 수 = 지시 수량 ÷ 칸 수. 사이클 타임은 소수 둘째 자리까지라 밀리초로 바꾸면 정수다
        val productionMillis = plannedQty / cavityCount * cycleTimeSec.movePointRight(3).longValueExact()
        val endAt = startAt.plus(Duration.ofMillis(setupMillis + productionMillis))

        return MoveSlotDto(startAt, endAt, needsSetup, fitsInWorkDay = !endAt.isAfter(WorkDay.endOf(workDate)))
    }
}
