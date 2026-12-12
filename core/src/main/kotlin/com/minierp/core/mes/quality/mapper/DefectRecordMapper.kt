package com.minierp.core.mes.quality.mapper

import com.minierp.core.mes.quality.domain.DefectGroupBy
import com.minierp.core.mes.quality.dto.internal.DefectSummaryRowDto
import com.minierp.core.mes.quality.dto.internal.DefectTimelineRowDto
import com.minierp.core.mes.quality.dto.internal.ShiftDefectQtyDto
import org.apache.ibatis.annotations.Mapper
import java.time.LocalDate
import java.time.LocalDateTime

@Mapper
interface DefectRecordMapper {

    /**
     * 작업지시 하나의 불량 수량을 발견한 시각의 교대별로 더한다. 유형은 가리지 않는다.
     * 발견한 시각이 from 이상 to 미만(그 작업지시의 작업일)이 아니면 교대를 비워 따로 더한다. 교대의 번호 순서이고 비운 것이 맨 뒤다.
     */
    fun findDefectQtyByShift(
        workOrderId: Long,
        from: LocalDateTime,
        to: LocalDateTime,
    ): List<ShiftDefectQtyDto>

    /**
     * 작업일이 fromDate 부터 toDate 까지인 작업지시의 만든 수량, 불량, 초기허용불량, 예상 불량 수를 groupBy 의 묶음마다 더한다.
     * groupBy 가 비면 범위 전체를 키 TOTAL 의 한 줄로 더하고, 작업지시가 없어도 0 인 한 줄을 돌려준다.
     */
    fun findDefectSummary(
        fromDate: LocalDate,
        toDate: LocalDate,
        groupBy: DefectGroupBy?,
        equipmentId: Long?,
        itemId: Long?,
    ): List<DefectSummaryRowDto>

    /**
     * from 부터 bucketHours 시간씩의 칸마다 찾은 불량을 유형별로 더한다. 칸은 to 까지이고 불량이 없는 칸도 유형이 빈 0 의 한 줄로 낸다.
     * 설비로 보면 찾은 시각이 to 전인 것만 세고, 작업지시로 보면 그 작업지시의 불량을 모두 세며 to 뒤에 찾은 것이 있으면 그 칸까지 늘린다.
     * 칸은 maxBucketCount 개를 넘지 않고, 그 뒤에 찾은 불량은 칸이 빈 줄로 유형마다 따로 낸다.
     */
    fun findDefectTimeline(
        from: LocalDateTime,
        to: LocalDateTime,
        bucketHours: Int,
        maxBucketCount: Int,
        equipmentId: Long?,
        workOrderId: Long?,
    ): List<DefectTimelineRowDto>
}
