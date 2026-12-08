package com.minierp.core.erp.planning.dto.internal

import java.time.LocalDate

/**
 * 계획한 수주 줄.
 *
 * @param readyDate 완제품이 준비되는 날. 재고로 채웠으면 계획한 날이다
 * @param lateDays 준비되는 날이 납기보다 며칠 뒤인가. 늦지 않으면 0 이다. 저장하지 않고 계산한 값이다
 */
data class PlannedLineDto(
    val orderNo: String,
    val lineNo: Long,
    val readyDate: LocalDate,
    val lateDays: Long,
)
