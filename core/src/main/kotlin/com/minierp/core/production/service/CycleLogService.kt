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
    ): List<ShiftCycleCountDto> =
        // 작업지시는 작업일을 넘기지 않는다. 작업일(06시 ~ 다음 날 06시) 밖에 찍힌 것은 세지 않는다
        cycleLogMapper.countByShift(workOrderId, WorkDay.startOf(workDate), WorkDay.endOf(workDate))
}
