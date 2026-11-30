package com.minierp.core.production.mapper

import com.minierp.core.production.dto.internal.ShiftCycleCountDto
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
}
