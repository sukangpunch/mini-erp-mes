package com.minierp.core.flow.dto.response

/** 계획하지 못했거나 보내지 못한 수주 줄과 그 이유. */
data class ProblemLineResponse(
    val orderNo: String,
    val lineNo: Long,
    val code: String,
    val message: String,
)
