package com.minierp.core.production.mapper

import com.minierp.core.production.domain.ProductionResult
import org.apache.ibatis.annotations.Mapper

@Mapper
interface ProductionResultMapper {

    /** 작업지시와 교대가 같은 줄이 없으면 넣고, 있으면 사이클 수와 수량만 고친다. 상태와 마감한 시각은 고치지 않는다. */
    fun mergeProductionResult(productionResult: ProductionResult)

    /** 작업지시 하나의 실적. 교대의 번호 순서다. */
    fun findByWorkOrderId(workOrderId: Long): List<ProductionResult>
}
