package com.minierp.core.erp.salesorder.exception

import com.minierp.core.global.exception.ErrorCode
import org.springframework.http.HttpStatus

enum class SalesOrderErrorCode(
    override val status: HttpStatus,
    override val code: String,
    override val message: String,
) : ErrorCode {
    SALES_ORDER_NOT_FOUND(HttpStatus.NOT_FOUND, "SALES_ORDER_NOT_FOUND", "수주를 찾을 수 없습니다"),
    CUSTOMER_NOT_FOUND(HttpStatus.UNPROCESSABLE_ENTITY, "SALES_ORDER_CUSTOMER_NOT_FOUND", "없는 고객입니다"),

    // 줄 하나라도 틀리면 수주 전체를 받지 않는다. 어느 줄이 왜 틀렸는지는 details 에 담는다
    INVALID_LINES(HttpStatus.UNPROCESSABLE_ENTITY, "SALES_ORDER_INVALID_LINES", "받을 수 없는 줄이 있어 수주 전체를 받지 않았습니다"),

    // 같은 고객의 같은 발주번호가 다른 내용으로 왔다. 수량을 바꾸는 것은 등록과 다른 일이고 지금은 지원하지 않는다
    DUPLICATE_CUSTOMER_PO_NO(
        HttpStatus.CONFLICT,
        "SALES_ORDER_DUPLICATE_CUSTOMER_PO_NO",
        "같은 고객 발주번호의 수주가 이미 있고 내용이 다릅니다",
    ),

    // 계획은 OPEN 인 줄에만 한다. 읽은 뒤에 다른 곳에서 상태가 바뀌었을 때 걸린다
    LINE_NOT_OPEN(HttpStatus.CONFLICT, "SALES_ORDER_LINE_NOT_OPEN", "접수 상태가 아닌 수주 줄입니다"),

    // 출하는 PLANNED 인 줄에만 한다. 줄을 잠근 뒤에 바꾸므로 걸리면 흐름이 틀린 것이다
    LINE_NOT_PLANNED(HttpStatus.CONFLICT, "SALES_ORDER_LINE_NOT_PLANNED", "계획된 상태가 아닌 수주 줄입니다"),

    LINE_NOT_FOUND(HttpStatus.NOT_FOUND, "SALES_ORDER_LINE_NOT_FOUND", "수주 줄을 찾을 수 없습니다"),
}
