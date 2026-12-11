package com.minierp.core.erp.stock.dto.internal

import com.minierp.core.erp.stock.domain.MovementType
import java.math.BigDecimal
import java.time.LocalDateTime

/** 품목 하나의 재고 이동 한 건. 원인은 번호 대신 작업지시 번호나 출하 번호로 읽는다. 원인이 아닌 쪽은 비어 있다. */
data class RecentMovementDto(
    val movementType: MovementType,
    /** 늘면 +, 줄면 - */
    val qty: BigDecimal,
    val occurredAt: LocalDateTime,
    val workOrderNo: String?,
    val shipmentNo: String?,
)
