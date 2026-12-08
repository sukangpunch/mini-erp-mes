package com.minierp.core.flow.dto.internal

import java.time.LocalDate

/**
 * 수주 줄 하나를 계획한 결과.
 *
 * @param readyDate 납품할 것이 준비되는 날
 * @param reservedQty 완제품 재고에서 예약한 수량. 성형품의 예약은 넣지 않는다
 */
data class LinePlanDto(
    val readyDate: LocalDate,
    val reservedQty: Long,
)
