package com.minierp.core.mes.production.mapper

import com.minierp.core.mes.production.domain.ProductionResult
import org.apache.ibatis.annotations.Mapper
import java.time.LocalDateTime

@Mapper
interface ProductionResultMapper {

    /** 작업지시와 교대가 같은 줄이 없으면 넣고, 열린 줄이 있으면 사이클 수와 수량만 고친다. 마감된 줄은 고치지 않는다. */
    fun mergeProductionResult(productionResult: ProductionResult)

    /** 마감된 실적 하나의 사이클 수와 수량을 고친다. 상태와 마감한 시각은 그대로 둔다. 고친 줄 수(1 또는 0)를 돌려준다. */
    fun correctClosedResult(productionResult: ProductionResult): Int

    /** 열린 실적 하나를 마감한다. 마감한 줄 수(1 또는 0)를 돌려준다. */
    fun closeProductionResult(
        workOrderId: Long,
        shiftId: Long,
        closedAt: LocalDateTime,
    ): Int

    /** 생산오더의 작업지시들에서 마감된 실적의 양품 합. 없으면 null 이다. */
    fun sumClosedGoodQty(productionOrderId: Long): Long?

    /** 생산오더의 작업지시들에서 마감된 것과 열린 것을 모두 더한 양품 합. 없으면 null 이다. */
    fun sumGoodQty(productionOrderId: Long): Long?

    /** 작업지시 하나의 실적. 교대의 번호 순서다. */
    fun findByWorkOrderId(workOrderId: Long): List<ProductionResult>
}
