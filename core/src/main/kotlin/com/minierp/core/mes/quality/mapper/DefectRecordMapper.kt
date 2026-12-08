package com.minierp.core.mes.quality.mapper

import com.minierp.core.mes.quality.dto.internal.ShiftDefectQtyDto
import org.apache.ibatis.annotations.Mapper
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
}
