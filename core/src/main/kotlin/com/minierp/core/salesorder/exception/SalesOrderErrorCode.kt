package com.minierp.core.salesorder.exception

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
}
