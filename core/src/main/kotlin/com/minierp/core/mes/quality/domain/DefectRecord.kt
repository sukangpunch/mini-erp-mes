package com.minierp.core.mes.quality.domain

import com.minierp.core.global.domain.MirrorsTable
import java.time.LocalDateTime

/** 검사에서 발견한 불량. 언제, 어느 작업지시에서, 어떤 유형이, 몇 개. 설비는 불량을 모르므로 사이클과 따로 적힌다. */
@MirrorsTable("defect_record")
data class DefectRecord(
    val defectRecordId: Long,
    val equipmentId: Long,
    /** 설비마다 올라가는 검사 보고 번호. 같은 보고가 두 번 와도 한 번만 적히게 한다 */
    val inspectionSeq: Long,
    val workOrderId: Long,
    val defectTypeCode: String,
    val qty: Long,
    /** 발견한 시각. 찍힌 시각은 알 수 없다 */
    val detectedAt: LocalDateTime,
)
