package com.minierp.core.mes.quality.policy

import com.minierp.core.mes.quality.domain.DefectBucket
import com.minierp.core.mes.quality.dto.internal.DefectTimelineBucketDto
import com.minierp.core.mes.quality.dto.internal.DefectTimelineDto
import com.minierp.core.mes.quality.dto.internal.DefectTimelineRowDto
import com.minierp.core.mes.quality.dto.internal.DefectTimelineTotalDto
import com.minierp.core.mes.quality.dto.internal.DefectTypeQtyDto

/** 매퍼가 칸과 유형마다 낸 줄을 칸으로 묶고 전체를 더한다(DTL-05, DTL-07). 칸의 순서는 매퍼가 준 순서다. */
object DefectTimelineAssembler {

    // 교대 칸은 작업일의 시작인 06시에 주간이 시작한다
    private const val DAY_SHIFT_START_HOUR = 6
    private const val DAY_SHIFT = "DAY"
    private const val NIGHT_SHIFT = "NIGHT"

    fun assemble(
        rows: List<DefectTimelineRowDto>,
        bucket: DefectBucket,
    ): DefectTimelineDto {
        // 칸이 빈 줄은 칸의 상한을 넘겨 찾은 불량이다. 칸에는 넣지 않고 전체에만 더한다
        val (inRange, beyond) = rows.partition { it.bucketStart != null }
        val buckets = inRange.mapNotNull { row -> row.bucketStart?.let { it to row } }.groupBy({ it.first }, { it.second }).map { (start, inBucket) ->
            DefectTimelineBucketDto(
                start = start,
                end = start.plusHours(bucket.hours.toLong()),
                shift = shiftOf(start.hour, bucket),
                defectQty = inBucket.sumOf { it.defectQty },
                startupScrapQty = inBucket.sumOf { it.startupScrapQty },
                byType = byTypeOf(inBucket),
            )
        }
        val total = DefectTimelineTotalDto(
            defectQty = rows.sumOf { it.defectQty },
            startupScrapQty = rows.sumOf { it.startupScrapQty },
            byType = byTypeOf(rows),
            beyondBucketsDefectQty = beyond.sumOf { it.defectQty },
        )

        return DefectTimelineDto(buckets, total)
    }

    private fun shiftOf(
        startHour: Int,
        bucket: DefectBucket,
    ): String? = when (bucket) {
        DefectBucket.HOUR -> null
        DefectBucket.SHIFT -> if (startHour == DAY_SHIFT_START_HOUR) DAY_SHIFT else NIGHT_SHIFT
    }

    // 불량이 없는 칸의 줄은 유형이 비어 있어 빠진다. 많은 유형부터 놓아 에이전트가 맨 앞만 읽어도 되게 한다
    private fun byTypeOf(rows: List<DefectTimelineRowDto>): List<DefectTypeQtyDto> =
        rows.mapNotNull { row -> row.defectTypeCode?.let { it to row.defectQty } }
            .groupBy({ it.first }, { it.second })
            .map { (code, qtys) -> DefectTypeQtyDto(code, qtys.sum()) }
            .filter { it.defectQty > 0 }
            .sortedWith(compareByDescending<DefectTypeQtyDto> { it.defectQty }.thenBy { it.defectTypeCode })
}
