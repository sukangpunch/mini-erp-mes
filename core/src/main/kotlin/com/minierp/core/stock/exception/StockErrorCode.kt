package com.minierp.core.stock.exception

import com.minierp.core.global.exception.ErrorCode
import org.springframework.http.HttpStatus

enum class StockErrorCode(
    override val status: HttpStatus,
    override val code: String,
    override val message: String,
) : ErrorCode {
    // 읽은 재고를 잡으려는 사이에 다른 예약이 가져가는 일이 되풀이됐다. 다시 시도하면 된다
    RESERVATION_CONTENDED(HttpStatus.CONFLICT, "STOCK_RESERVATION_CONTENDED", "다른 예약이 계속 끼어들어 재고를 예약하지 못했습니다"),

    // 정정으로 재고를 줄여야 하는데 창고에 그만큼이 없다(조립에 쓰였거나 출하됨). 어떻게 맞출지는 조립과 출하 조각에서 정한다
    CORRECTION_EXCEEDS_STOCK(HttpStatus.UNPROCESSABLE_ENTITY, "STOCK_CORRECTION_EXCEEDS_STOCK", "정정으로 줄일 재고가 창고에 없습니다"),
}
