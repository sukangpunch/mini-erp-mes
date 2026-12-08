package com.minierp.core.erp.stock.exception

import com.minierp.core.global.exception.ErrorCode
import org.springframework.http.HttpStatus

enum class StockErrorCode(
    override val status: HttpStatus,
    override val code: String,
    override val message: String,
) : ErrorCode {
    // 읽은 재고를 잡으려는 사이에 다른 예약이 가져가는 일이 되풀이됐다. 다시 시도하면 된다
    RESERVATION_CONTENDED(HttpStatus.CONFLICT, "STOCK_RESERVATION_CONTENDED", "다른 예약이 계속 끼어들어 재고를 예약하지 못했습니다"),

    // 정정으로 재고를 줄여야 하는데 창고에 그만큼이 없다(조립에 쓰였거나 출하됨). 그 정정만 되돌리고 알린다(ASM-05)
    CORRECTION_EXCEEDS_STOCK(HttpStatus.UNPROCESSABLE_ENTITY, "STOCK_CORRECTION_EXCEEDS_STOCK", "정정으로 줄일 재고가 창고에 없습니다"),

    // 조립이 쓴 성형품이 아직 장부에 들어오지 않았다(사출 실적이 마감 전). 조립 마감을 기다리고 다음 계산에서 다시 본다(ASM-02)
    SEMI_STOCK_SHORT(HttpStatus.CONFLICT, "STOCK_SEMI_STOCK_SHORT", "조립이 쓴 성형품이 아직 장부에 없습니다"),

    // 수주 줄 몫으로 예약은 되어 있는데 창고에 그만큼이 없다(정정으로 실물이 줄어 예약이 현재고를 넘음). 그 줄은 보내지 않는다
    SHIPMENT_EXCEEDS_STOCK(HttpStatus.UNPROCESSABLE_ENTITY, "STOCK_SHIPMENT_EXCEEDS_STOCK", "보낼 완제품이 창고에 없습니다"),
}
