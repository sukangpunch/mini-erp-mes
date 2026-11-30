package com.minierp.core.production.service

import com.minierp.core.master.domain.WorkDay
import com.minierp.core.production.dto.internal.ShiftCycleCountDto
import com.minierp.core.production.mapper.CycleLogMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate

@Service
class CycleLogService(
    private val cycleLogMapper: CycleLogMapper,
) {

    /** 작업지시 하나가 그 작업일에 찍은 사이클을 교대별로 센다. */
    @Transactional(readOnly = true)
    fun countByShift(
        workOrderId: Long,
        workDate: LocalDate,
    ): List<ShiftCycleCountDto> {
        // 작업지시는 작업일을 넘기지 않는다. 작업일(06시 ~ 다음 날 06시) 밖에 찍힌 것은 세지 않는다
        val counts = cycleLogMapper.countByShift(workOrderId, WorkDay.startOf(workDate), WorkDay.endOf(workDate))

        // 교대 테이블이 비었거나 하루를 다 덮지 않으면 찍은 것이 조용히 실적에서 빠진다. 빼고 적지 않고 멈춘다
        check(counts.none { it.shiftId == null }) { "어느 교대에도 들지 않는 사이클이 있다. 교대 테이블이 하루를 다 덮는지 확인한다: 작업지시 $workOrderId" }
        return counts
    }
}
