package com.minierp.core.mcp.defect.dto.response

import com.minierp.core.mes.quality.domain.DefectBucket
import com.minierp.core.mes.quality.dto.internal.DefectTimelineDto
import java.time.LocalDate

/** 불량 시간대 도구의 답. 본 대상(설비나 작업지시 가운데 하나), 작업일의 범위, 칸의 크기, 시각 순서의 칸들, 전체의 합. */
data class DefectTimelineToolResponse(
    val equipmentCode: String?,
    val workOrderNo: String?,
    val fromDate: LocalDate,
    val toDate: LocalDate,
    val bucket: DefectBucket,
    val buckets: List<DefectTimelineBucketToolResponse>,
    val total: DefectTimelineTotalToolResponse,
) {
    companion object {
        fun of(
            equipmentCode: String?,
            workOrderNo: String?,
            fromDate: LocalDate,
            toDate: LocalDate,
            bucket: DefectBucket,
            timeline: DefectTimelineDto,
        ) = DefectTimelineToolResponse(
            equipmentCode = equipmentCode,
            workOrderNo = workOrderNo,
            fromDate = fromDate,
            toDate = toDate,
            bucket = bucket,
            buckets = timeline.buckets.map(DefectTimelineBucketToolResponse::from),
            total = DefectTimelineTotalToolResponse.from(timeline.total),
        )
    }
}
