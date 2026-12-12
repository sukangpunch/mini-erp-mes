package com.minierp.core.mcp.production.dto.response

import com.minierp.core.mes.production.dto.internal.ProcessTrendDto
import com.minierp.core.mes.quality.domain.DefectBucket
import java.time.LocalDate

/** 공정값 추이 도구의 답. 본 대상(설비나 작업지시 가운데 하나), 작업일의 범위, 칸의 크기, 시각 순서의 칸들, 기간 전체. */
data class ProcessTrendToolResponse(
    val equipmentCode: String?,
    val workOrderNo: String?,
    val fromDate: LocalDate,
    val toDate: LocalDate,
    val bucket: DefectBucket,
    val buckets: List<ProcessTrendBucketToolResponse>,
    val total: ProcessTrendTotalToolResponse,
) {
    companion object {
        fun of(
            equipmentCode: String?,
            workOrderNo: String?,
            fromDate: LocalDate,
            toDate: LocalDate,
            bucket: DefectBucket,
            trend: ProcessTrendDto,
        ) = ProcessTrendToolResponse(
            equipmentCode = equipmentCode,
            workOrderNo = workOrderNo,
            fromDate = fromDate,
            toDate = toDate,
            bucket = bucket,
            buckets = trend.buckets.map(ProcessTrendBucketToolResponse::from),
            total = ProcessTrendTotalToolResponse.from(trend.total),
        )
    }
}
