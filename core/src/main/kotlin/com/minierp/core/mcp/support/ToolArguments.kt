package com.minierp.core.mcp.support

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.exception.CommonErrorCode.INVALID_REQUEST
import com.minierp.core.mes.quality.domain.DefectBucket
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

private const val ABSENT = "없음"

// 도구의 날짜와 시각은 글로 받는다. 모양이 틀리면 어느 칸의 어떤 값인지 알려야 에이전트가 고쳐 다시 부른다

/** 연-월-일(2026-12-04)을 읽는다. */
fun parseDate(
    name: String,
    value: String,
): LocalDate = try {
    LocalDate.parse(value)
} catch (e: DateTimeParseException) {
    throw BusinessException(INVALID_REQUEST, listOf("$name 는 2026-12-04 모양이어야 합니다: $value"))
}

/** 연-월-일T시:분(2026-12-04T06:00)을 읽는다. 게임 시각이고 한국 시간이다. */
fun parseDateTime(
    name: String,
    value: String,
): LocalDateTime = try {
    LocalDateTime.parse(value)
} catch (e: DateTimeParseException) {
    throw BusinessException(INVALID_REQUEST, listOf("$name 는 2026-12-04T06:00 모양이어야 합니다: $value"))
}

/** 시간 칸의 크기(HOUR, SHIFT)를 읽는다. 불량 시간대와 공정값 추이가 같은 칸을 쓴다. */
fun parseBucket(value: String): DefectBucket =
    DefectBucket.entries.firstOrNull { it.name == value }
        ?: throw BusinessException(INVALID_REQUEST, listOf("bucket 은 ${DefectBucket.entries.joinToString(", ")} 가운데 하나여야 합니다: $value"))

/**
 * 읽다가 난 업무 오류의 글을 errors 에 모으고 빈 값을 돌려준다.
 * 틀린 입력을 모두 모아 한 번에 알려야 에이전트가 하나를 고쳐 다시 불러서야 다음 것을 알게 되지 않는다.
 */
fun <T> collectErrors(
    errors: MutableList<String>,
    read: () -> T,
): T? = try {
    read()
} catch (e: BusinessException) {
    errors += e.details
    null
}

/** 대상은 설비와 작업지시 가운데 하나다. 설비는 작업일의 범위를 받고, 작업지시는 그 작업일이 기간이라 받지 않는다. 글에 받은 값을 담는다. */
fun targetErrors(
    equipmentCode: String?,
    workOrderNo: String?,
    fromDate: String?,
    toDate: String?,
): List<String> {
    val targets = "${valueOf("equipmentCode", equipmentCode)}, ${valueOf("workOrderNo", workOrderNo)}"
    val dates = "${valueOf("fromDate", fromDate)}, ${valueOf("toDate", toDate)}"

    return when {
        (equipmentCode == null) == (workOrderNo == null) -> listOf("equipmentCode 와 workOrderNo 가운데 하나만 주어야 합니다: $targets")
        equipmentCode != null && (fromDate == null || toDate == null) -> listOf("설비로 볼 때는 fromDate 와 toDate 가 필요합니다: $dates")
        workOrderNo != null && (fromDate != null || toDate != null) -> listOf("작업지시로 볼 때는 fromDate 와 toDate 를 주지 않습니다: $dates")
        else -> emptyList()
    }
}

private fun valueOf(
    name: String,
    value: String?,
): String = "$name=${value ?: ABSENT}"

/**
 * 한 번에 모으는 작업일의 수를 묶는다. 더 긴 기간은 나눠 부르게 한다.
 * label 은 어느 칸의 상한인지를 앞에 붙이고, 상한을 모르면(칸의 크기가 틀렸으면) 순서만 본다.
 */
fun rangeErrors(
    from: LocalDate,
    to: LocalDate,
    maxWorkDays: Int?,
    label: String,
): List<String> = when {
    to.isBefore(from) -> listOf("toDate 는 fromDate 보다 앞설 수 없습니다: $from ~ $to")
    maxWorkDays != null && ChronoUnit.DAYS.between(from, to) + 1 > maxWorkDays ->
        listOf("${label}기간은 $maxWorkDays 작업일을 넘을 수 없습니다: $from ~ $to")
    else -> emptyList()
}
