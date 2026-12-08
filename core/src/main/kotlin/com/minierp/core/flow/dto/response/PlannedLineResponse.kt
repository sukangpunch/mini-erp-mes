package com.minierp.core.flow.dto.response

import com.minierp.core.flow.dto.internal.PlannedLineDto
import java.time.LocalDate

/** 계획한 수주 줄. reservedQty 는 재고에서 잡은 것, makeQty 는 새로 만들 것이다. lateDays 가 0 보다 크면 납기보다 늦는다. */
data class PlannedLineResponse(
    val orderNo: String,
    val lineNo: Long,
    val itemCode: String,
    val orderQty: Long,
    val reservedQty: Long,
    val makeQty: Long,
    val readyDate: LocalDate,
    val lateDays: Long,
) {
    companion object {
        fun from(line: PlannedLineDto) = PlannedLineResponse(
            line.orderNo,
            line.lineNo,
            line.itemCode,
            line.orderQty,
            line.reservedQty,
            line.makeQty,
            line.readyDate,
            line.lateDays,
        )
    }
}
