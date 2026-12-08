package com.minierp.core.mes.production.mapper

import com.minierp.core.mes.production.domain.CycleLog
import com.minierp.core.mes.production.dto.internal.ShiftCycleCountDto
import org.apache.ibatis.annotations.Mapper
import java.time.LocalDateTime

@Mapper
interface CycleLogMapper {

    /**
     * 작업지시 하나의 사이클을 교대별로 센다. 찍힌 시각이 from 이상 to 미만인 것만 센다.
     * 사이클 로그는 하루 단위 파티션이라 시각의 범위가 있어야 읽을 파티션이 좁혀진다. 교대의 번호 순서다.
     */
    fun countByShift(
        workOrderId: Long,
        from: LocalDateTime,
        to: LocalDateTime,
    ): List<ShiftCycleCountDto>

    /** 같은 설비, 같은 순번이 없을 때만 넣는다. 넣었으면 1, 이미 있으면 0 이다. 있는 줄은 고치지 않는다(COL-01, COL-02). */
    fun mergeCycleLog(cycleLog: CycleLog): Int

    /** 설비와 순번으로 사이클 하나. 없으면 null 이다. */
    fun findCycleLog(
        equipmentId: Long,
        cycleSeq: Long,
    ): CycleLog?
}
