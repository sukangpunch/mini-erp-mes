package com.minierp.core.erp.planning.dto.internal

import com.minierp.core.global.exception.ErrorCode

/** 계획하지 못해 건너뛴 수주 줄과 그 이유. */
data class SkippedLineDto(
    val orderNo: String,
    val lineNo: Long,
    val reason: ErrorCode,
)
