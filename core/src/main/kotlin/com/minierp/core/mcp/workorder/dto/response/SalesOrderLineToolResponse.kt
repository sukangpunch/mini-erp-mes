package com.minierp.core.mcp.workorder.dto.response

import java.time.LocalDate

/** 옮기는 작업지시가 채우는 수주 줄. */
data class SalesOrderLineToolResponse(
    val orderNo: String,
    val lineNo: Long,
    val dueDate: LocalDate,
)
