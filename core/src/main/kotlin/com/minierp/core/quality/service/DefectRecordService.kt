package com.minierp.core.quality.service

import com.minierp.core.quality.dto.internal.ShiftDefectQtyDto
import com.minierp.core.quality.mapper.DefectRecordMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class DefectRecordService(
    private val defectRecordMapper: DefectRecordMapper,
) {

    /** 작업지시 하나의 불량 수량을 발견한 시각의 교대별로 더한다. */
    @Transactional(readOnly = true)
    fun findDefectQtyByShift(workOrderId: Long): List<ShiftDefectQtyDto> = defectRecordMapper.findDefectQtyByShift(workOrderId)
}
