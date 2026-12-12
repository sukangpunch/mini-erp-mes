package com.minierp.core.mes.quality.service

import com.minierp.core.master.domain.WorkDay
import com.minierp.core.mes.quality.domain.DefectBucket
import com.minierp.core.mes.quality.domain.DefectGroupBy
import com.minierp.core.mes.quality.dto.internal.DefectSummaryDto
import com.minierp.core.mes.quality.dto.internal.DefectSummaryLineDto
import com.minierp.core.mes.quality.dto.internal.DefectTimelineDto
import com.minierp.core.mes.quality.dto.internal.ShiftDefectQtyDto
import com.minierp.core.mes.quality.mapper.DefectRecordMapper
import com.minierp.core.mes.quality.policy.DefectRateCalculator
import com.minierp.core.mes.quality.policy.DefectTimelineAssembler
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.time.LocalDate

@Service
class DefectRecordService(
    private val defectRecordMapper: DefectRecordMapper,
) {

    /** 작업지시 하나의 불량 수량을 발견한 시각의 교대별로 더한다. 그 작업일 밖에서 발견한 것은 교대가 비어 있다. */
    @Transactional(readOnly = true)
    fun findDefectQtyByShift(
        workOrderId: Long,
        workDate: LocalDate,
    ): List<ShiftDefectQtyDto> =
        // 다음 날 아침에 발견한 불량은 시와 분으로는 주간이지만 이 작업지시의 주간이 아니다. 작업일 안의 것만 교대를 정한다
        defectRecordMapper.findDefectQtyByShift(workOrderId, WorkDay.startOf(workDate), WorkDay.endOf(workDate))

    /** 작업일이 fromDate 부터 toDate 까지인 작업지시의 불량을 groupBy 로 묶고, 같은 범위의 합계를 함께 준다(DEF-07). */
    // 묶음과 합계를 두 번에 읽으므로 그 사이에 1분 재계산이 커밋돼도 둘이 같은 시점을 보게 한다. Oracle 의 읽기는 이 수준에서도 잠그지 않는다
    @Transactional(readOnly = true, isolation = Isolation.SERIALIZABLE)
    fun summarize(
        fromDate: LocalDate,
        toDate: LocalDate,
        groupBy: DefectGroupBy,
        equipmentId: Long?,
        itemId: Long?,
    ): DefectSummaryDto {
        val lines = defectRecordMapper.findDefectSummary(fromDate, toDate, groupBy, equipmentId, itemId)
            .map(DefectRateCalculator::calculate)
            .sortedWith(orderOf(groupBy))
        // 묶기 기준을 비우면 매퍼는 작업지시가 없어도 한 줄을 준다
        val total = DefectRateCalculator.calculate(defectRecordMapper.findDefectSummary(fromDate, toDate, null, equipmentId, itemId).single())

        return DefectSummaryDto(lines, total)
    }

    /** 설비 하나의 불량을 작업일 범위의 칸마다 찾은 시각으로 센다(DTL-03, DTL-04). */
    @Transactional(readOnly = true)
    fun timelineOfEquipment(
        equipmentId: Long,
        fromDate: LocalDate,
        toDate: LocalDate,
        bucket: DefectBucket,
    ): DefectTimelineDto =
        DefectTimelineAssembler.assemble(
            defectRecordMapper.findDefectTimeline(WorkDay.startOf(fromDate), WorkDay.endOf(toDate), bucket.hours, bucket.maxBucketCount, equipmentId, null),
            bucket,
        )

    /** 작업지시 하나의 불량을 그 작업일의 칸마다 센다. 작업일이 끝난 뒤 찾은 불량이 있으면 칸의 상한까지 그 칸으로 늘어난다(DTL-04). */
    @Transactional(readOnly = true)
    fun timelineOfWorkOrder(
        workOrderId: Long,
        workDate: LocalDate,
        bucket: DefectBucket,
    ): DefectTimelineDto =
        DefectTimelineAssembler.assemble(
            defectRecordMapper.findDefectTimeline(WorkDay.startOf(workDate), WorkDay.endOf(workDate), bucket.hours, bucket.maxBucketCount, null, workOrderId),
            bucket,
        )

    // 에이전트가 맨 위부터 읽으면 가장 나쁜 것을 보게 한다. 불량률이 빈 묶음(실적 재계산 전)은 견줄 수 없어 맨 아래다(DEF-09)
    private fun orderOf(groupBy: DefectGroupBy): Comparator<DefectSummaryLineDto> =
        when (groupBy) {
            DefectGroupBy.DEFECT_TYPE -> compareByDescending<DefectSummaryLineDto> { it.defectQty }
            DefectGroupBy.LINE, DefectGroupBy.EQUIPMENT, DefectGroupBy.ITEM ->
                compareBy<DefectSummaryLineDto, BigDecimal?>(nullsLast(reverseOrder())) { it.defectRate }
        }.thenBy { it.groupKey }
}
