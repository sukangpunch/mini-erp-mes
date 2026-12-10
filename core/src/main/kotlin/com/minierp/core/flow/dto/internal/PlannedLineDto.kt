package com.minierp.core.flow.dto.internal

import java.time.LocalDate

/**
 * 계획한 수주 줄. 확인 카드에 보인다(CNF-01-1).
 *
 * @param reservedQty 완제품 재고에서 예약한 수량
 * @param makeQty 새로 조립할 양품의 수. 주문 수량에서 예약을 뺀 것이다
 * @param readyDate 완제품이 준비되는 날. 재고로 채웠으면 계획한 날이다
 * @param lateDays 준비되는 날이 납기보다 며칠 뒤인가. 늦지 않으면 0 이다. 저장하지 않고 계산한 값이다
 */
data class PlannedLineDto(
    val orderNo: String,
    val lineNo: Long,
    val itemCode: String,
    val orderQty: Long,
    val reservedQty: Long,
    val makeQty: Long,
    val readyDate: LocalDate,
    val lateDays: Long,
)
