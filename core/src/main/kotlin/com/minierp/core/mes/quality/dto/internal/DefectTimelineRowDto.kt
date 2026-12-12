package com.minierp.core.mes.quality.dto.internal

import java.time.LocalDateTime

/**
 * 불량 시간대의 칸 하나에서 유형 하나의 불량 합. 불량이 없는 칸은 유형이 비고 수가 0 인 한 줄이다.
 * 칸의 상한을 넘겨 찾은 불량은 칸이 비어 있다.
 */
data class DefectTimelineRowDto(
    val bucketStart: LocalDateTime?,
    val defectTypeCode: String?,
    val defectQty: Long,
    val startupScrapQty: Long,
)
