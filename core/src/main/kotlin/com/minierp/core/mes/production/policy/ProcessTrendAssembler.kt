package com.minierp.core.mes.production.policy

import com.minierp.core.mes.production.domain.ProcessValue
import com.minierp.core.mes.production.dto.internal.ProcessStatDto
import com.minierp.core.mes.production.dto.internal.ProcessTrendBucketDto
import com.minierp.core.mes.production.dto.internal.ProcessTrendDto
import com.minierp.core.mes.production.dto.internal.ProcessTrendRowDto
import com.minierp.core.mes.production.dto.internal.ProcessTrendTotalDto
import com.minierp.core.mes.quality.domain.DefectBucket
import java.time.LocalDateTime

/**
 * 매퍼가 사이클이 있는 칸과 기간 전체(칸이 빈 줄)만 낸 것을 from 부터 to 까지의 모든 칸으로 채운다(PTR-07).
 * 칸은 불량 시간대와 같은 크기다(PTR-02). 고른 공정값만 정해진 순서로 담고, 고르지 않았으면 여덟을 모두 담는다(PTR-04).
 */
object ProcessTrendAssembler {

    // 교대 칸은 작업일의 시작인 06시에 주간이 시작한다
    private const val DAY_SHIFT_START_HOUR = 6
    private const val DAY_SHIFT = "DAY"
    private const val NIGHT_SHIFT = "NIGHT"
    private val EMPTY_STAT = ProcessStatDto(null, null, null)

    fun assemble(
        rows: List<ProcessTrendRowDto>,
        from: LocalDateTime,
        to: LocalDateTime,
        bucket: DefectBucket,
        values: List<ProcessValue>,
    ): ProcessTrendDto {
        val chosen = values.ifEmpty { ProcessValue.entries }.distinct().sortedBy { it.ordinal }
        val startToRow = rows.mapNotNull { row -> row.bucketStart?.let { it to row } }.toMap()
        val totalRow = rows.firstOrNull { it.bucketStart == null }

        val buckets = generateSequence(from) { it.plusHours(bucket.hours.toLong()) }
            .takeWhile { it.isBefore(to) }
            .map { start ->
                val row = startToRow[start]
                ProcessTrendBucketDto(start, start.plusHours(bucket.hours.toLong()), shiftOf(start.hour, bucket), row?.cycleCount ?: 0, statsOf(row, chosen))
            }
            .toList()
        return ProcessTrendDto(buckets, ProcessTrendTotalDto(totalRow?.cycleCount ?: 0, statsOf(totalRow, chosen)))
    }

    private fun shiftOf(
        startHour: Int,
        bucket: DefectBucket,
    ): String? = when (bucket) {
        DefectBucket.HOUR -> null
        DefectBucket.SHIFT -> if (startHour == DAY_SHIFT_START_HOUR) DAY_SHIFT else NIGHT_SHIFT
    }

    // 사이클이 없는 칸은 줄이 없어 모든 공정값이 비어 있다
    private fun statsOf(
        row: ProcessTrendRowDto?,
        values: List<ProcessValue>,
    ): Map<ProcessValue, ProcessStatDto> = values.associateWith { value -> row?.let { statOf(it, value) } ?: EMPTY_STAT }

    private fun statOf(
        row: ProcessTrendRowDto,
        value: ProcessValue,
    ): ProcessStatDto = when (value) {
        ProcessValue.CYCLE_TIME_SEC -> ProcessStatDto(row.cycleTimeSecAvg, row.cycleTimeSecMin, row.cycleTimeSecMax)
        ProcessValue.BARREL_TEMP -> ProcessStatDto(row.barrelTempAvg, row.barrelTempMin, row.barrelTempMax)
        ProcessValue.MOLD_TEMP -> ProcessStatDto(row.moldTempAvg, row.moldTempMin, row.moldTempMax)
        ProcessValue.HOPPER_TEMP -> ProcessStatDto(row.hopperTempAvg, row.hopperTempMin, row.hopperTempMax)
        ProcessValue.INJECTION_PRESSURE -> ProcessStatDto(row.injectionPressureAvg, row.injectionPressureMin, row.injectionPressureMax)
        ProcessValue.INJECTION_SPEED -> ProcessStatDto(row.injectionSpeedAvg, row.injectionSpeedMin, row.injectionSpeedMax)
        ProcessValue.FILLING_TIME_SEC -> ProcessStatDto(row.fillingTimeSecAvg, row.fillingTimeSecMin, row.fillingTimeSecMax)
        ProcessValue.CUSHION -> ProcessStatDto(row.cushionAvg, row.cushionMin, row.cushionMax)
    }
}
