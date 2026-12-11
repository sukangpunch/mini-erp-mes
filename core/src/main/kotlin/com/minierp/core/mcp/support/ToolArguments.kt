package com.minierp.core.mcp.support

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.exception.CommonErrorCode.INVALID_REQUEST
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeParseException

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
