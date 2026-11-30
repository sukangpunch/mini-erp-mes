package com.minierp.core.quality.mapper

import com.minierp.core.quality.dto.internal.ShiftDefectQtyDto
import org.apache.ibatis.annotations.Mapper

@Mapper
interface DefectRecordMapper {

    /** 작업지시 하나의 불량 수량을 발견한 시각의 교대별로 더한다. 유형은 가리지 않는다. 교대의 번호 순서다. */
    fun findDefectQtyByShift(workOrderId: Long): List<ShiftDefectQtyDto>
}
