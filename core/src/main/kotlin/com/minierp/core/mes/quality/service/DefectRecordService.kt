package com.minierp.core.mes.quality.service

import com.minierp.core.master.domain.WorkDay
import com.minierp.core.mes.quality.dto.internal.ShiftDefectQtyDto
import com.minierp.core.mes.quality.mapper.DefectRecordMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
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
}
