package com.minierp.core.planning.mapper

import com.minierp.core.planning.domain.ProductionOrder
import org.apache.ibatis.annotations.Mapper

@Mapper
interface ProductionOrderMapper {

    /** 생산오더의 번호를 시퀀스에서 먼저 받는다. */
    fun findNextProductionOrderId(): Long

    fun insertProductionOrder(productionOrder: ProductionOrder)
}
