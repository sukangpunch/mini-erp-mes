package com.minierp.core.erp.planning.mapper

import com.minierp.core.erp.planning.domain.ProductionOrder
import com.minierp.core.erp.planning.domain.ProductionOrderStatus
import org.apache.ibatis.annotations.Mapper

@Mapper
interface ProductionOrderMapper {

    /** 생산오더의 번호를 시퀀스에서 먼저 받는다. */
    fun findNextProductionOrderId(): Long

    fun insertProductionOrder(productionOrder: ProductionOrder)

    /** 생산오더 하나. 없으면 null 이다. */
    fun findById(productionOrderId: Long): ProductionOrder?

    /** 생산오더 하나를 잠그고 읽는다. 잠겨 있으면 풀릴 때까지 기다린다. 없으면 null 이다. */
    fun findByIdForUpdate(productionOrderId: Long): ProductionOrder?

    /** 지금 상태가 from 일 때만 to 로 바꾼다. 바꾼 줄 수(1 또는 0)를 돌려준다. */
    fun updateStatus(
        productionOrderId: Long,
        from: ProductionOrderStatus,
        to: ProductionOrderStatus,
    ): Int
}
