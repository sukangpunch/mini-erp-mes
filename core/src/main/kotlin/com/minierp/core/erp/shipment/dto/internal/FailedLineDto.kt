package com.minierp.core.erp.shipment.dto.internal

import com.minierp.core.global.exception.ErrorCode

/** 업무 오류로 보내지 못한 수주 줄과 그 이유. */
data class FailedLineDto(
    val orderNo: String,
    val lineNo: Long,
    val errorCode: ErrorCode,
)
