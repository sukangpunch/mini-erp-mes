package com.minierp.core.mes.production.service

import com.minierp.core.master.domain.WorkDay
import com.minierp.core.mes.production.domain.CycleLog
import com.minierp.core.mes.production.domain.ProcessValue
import com.minierp.core.mes.production.domain.RecordOutcome
import com.minierp.core.mes.production.dto.internal.ProcessTrendDto
import com.minierp.core.mes.production.dto.internal.ShiftCycleCountDto
import com.minierp.core.mes.production.mapper.CycleLogMapper
import com.minierp.core.mes.production.policy.ProcessTrendAssembler
import com.minierp.core.mes.quality.domain.DefectBucket
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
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

    /** 설비의 공정값을 작업일의 범위에서 칸마다 본다. 시작 작업일의 06시부터 끝 작업일 다음 날의 06시 전까지다(PTR-01). */
    @Transactional(readOnly = true)
    fun trendOfEquipment(
        equipmentId: Long,
        fromDate: LocalDate,
        toDate: LocalDate,
        bucket: DefectBucket,
        values: List<ProcessValue>,
    ): ProcessTrendDto {
        val from = WorkDay.startOf(fromDate)
        val to = WorkDay.endOf(toDate)

        return ProcessTrendAssembler.assemble(cycleLogMapper.findProcessTrend(from, to, bucket.hours, equipmentId, null), from, to, bucket, values)
    }

    /** 작업지시 하나의 공정값을 그 작업일의 칸마다 본다. 작업지시는 작업일을 넘기지 않으므로 그 작업일이 기간이다(PTR-01). */
    @Transactional(readOnly = true)
    fun trendOfWorkOrder(
        workOrderId: Long,
        workDate: LocalDate,
        bucket: DefectBucket,
        values: List<ProcessValue>,
    ): ProcessTrendDto {
        val from = WorkDay.startOf(workDate)
        val to = WorkDay.endOf(workDate)

        return ProcessTrendAssembler.assemble(cycleLogMapper.findProcessTrend(from, to, bucket.hours, null, workOrderId), from, to, bucket, values)
    }

    /** 설비가 보낸 사이클 하나를 적는다. 같은 설비, 같은 순번이 이미 있으면 내용을 견줘 버리거나(COL-01) 부딪혔다고 알린다(COL-02). */
    @Transactional
    fun record(cycleLog: CycleLog): RecordOutcome {
        if (cycleLogMapper.mergeCycleLog(cycleLog) == 1) return RecordOutcome.RECORDED

        val existing = checkNotNull(cycleLogMapper.findCycleLog(cycleLog.equipmentId, cycleLog.cycleSeq)) {
            "넣지 않았는데 같은 순번의 사이클이 없다: 설비 ${cycleLog.equipmentId}, 순번 ${cycleLog.cycleSeq}"
        }
        return if (hasSameContent(existing, cycleLog)) RecordOutcome.DUPLICATE else RecordOutcome.CONFLICT
    }

    // DB 는 250.40 을 250.4 로 돌려주므로 소수는 자릿수를 빼고 값으로 견준다
    private fun hasSameContent(
        existing: CycleLog,
        incoming: CycleLog,
    ): Boolean = existing.workOrderId == incoming.workOrderId &&
        existing.occurredAt == incoming.occurredAt &&
        listOf(
            existing.cycleTimeSec to incoming.cycleTimeSec,
            existing.barrelTemp to incoming.barrelTemp,
            existing.moldTemp to incoming.moldTemp,
            existing.hopperTemp to incoming.hopperTemp,
            existing.injectionPressure to incoming.injectionPressure,
            existing.injectionSpeed to incoming.injectionSpeed,
            existing.fillingTimeSec to incoming.fillingTimeSec,
            existing.cushion to incoming.cushion,
        ).all { (a, b) -> hasSameValue(a, b) }

    private fun hasSameValue(
        a: BigDecimal?,
        b: BigDecimal?,
    ): Boolean = if (a == null || b == null) a == b else a.compareTo(b) == 0
}
