package com.minierp.core.mes.production.dto.internal

import com.minierp.core.global.exception.ErrorCode

/** 다시 계산하지 못한 작업지시와 그 이유. */
data class FailedWorkOrderDto(
    val workOrderId: Long,
    val reason: ErrorCode,
)
