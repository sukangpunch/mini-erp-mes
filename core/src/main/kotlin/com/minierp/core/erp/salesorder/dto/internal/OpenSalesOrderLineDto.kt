package com.minierp.core.erp.salesorder.dto.internal

import java.time.LocalDate

/** 계획을 기다리는 수주 줄. 계획이 줄 하나를 다루는 데 필요한 것만 수주번호와 함께 읽은 결과다. */
data class OpenSalesOrderLineDto(
    val salesOrderLineId: Long,
    val orderNo: String,
    /** 한 수주 안에서 1부터 매기는 줄 번호 */
    val lineNo: Long,
    /** 완제품 */
    val itemId: Long,
    val itemCode: String,
    val orderQty: Long,
    val dueDate: LocalDate,
)
