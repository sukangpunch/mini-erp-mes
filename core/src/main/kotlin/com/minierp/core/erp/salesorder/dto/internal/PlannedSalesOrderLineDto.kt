package com.minierp.core.erp.salesorder.dto.internal

/** 보낼 차례가 된 계획된 수주 줄. 출하가 줄을 잠그고 다시 읽으므로 알아보는 데 필요한 것만 읽은 결과다. */
data class PlannedSalesOrderLineDto(
    val salesOrderLineId: Long,
    val orderNo: String,
    /** 한 수주 안에서 1부터 매기는 줄 번호 */
    val lineNo: Long,
)
