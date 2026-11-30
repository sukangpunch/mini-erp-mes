package com.minierp.core.planning.mapper

import com.minierp.core.planning.domain.ProductionOrder
import com.minierp.core.planning.domain.ProductionOrderStatus
import org.apache.ibatis.annotations.Mapper

@Mapper
interface ProductionOrderMapper {

    /** 생산오더의 번호를 시퀀스에서 먼저 받는다. */
    fun findNextProductionOrderId(): Long

    fun insertProductionOrder(productionOrder: ProductionOrder)

    /** 지금 상태가 from 일 때만 to 로 바꾼다. 바꾼 줄 수(1 또는 0)를 돌려준다. */
    fun updateStatus(
        productionOrderId: Long,
        from: ProductionOrderStatus,
        to: ProductionOrderStatus,
    ): Int
}
