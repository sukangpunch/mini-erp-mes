package com.minierp.core.mcp.defect.dto.response

import com.minierp.core.mes.quality.dto.internal.DefectTimelineBucketDto
import java.time.LocalDateTime

/**
 * 불량 시간대의 칸 하나(start 이상 end 미만). shift 는 교대 칸일 때만 DAY 나 NIGHT 다.
 * startupScrapQty 는 defectQty 가운데 초기허용불량의 수이고, byType 은 0 이 아닌 유형만 많은 순서로 담는다.
 */
data class DefectTimelineBucketToolResponse(
    val start: LocalDateTime,
    val end: LocalDateTime,
    val shift: String?,
    val defectQty: Long,
    val startupScrapQty: Long,
    val byType: List<DefectTypeQtyToolResponse>,
) {
    companion object {
        fun from(bucket: DefectTimelineBucketDto) = DefectTimelineBucketToolResponse(
            start = bucket.start,
            end = bucket.end,
            shift = bucket.shift,
            defectQty = bucket.defectQty,
            startupScrapQty = bucket.startupScrapQty,
            byType = bucket.byType.map(DefectTypeQtyToolResponse::from),
        )
    }
}
