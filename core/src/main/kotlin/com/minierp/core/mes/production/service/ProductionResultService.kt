package com.minierp.core.mes.production.service

import com.minierp.core.mes.production.domain.ProductionResult
import com.minierp.core.mes.production.domain.ResultStatus
import com.minierp.core.mes.production.dto.internal.ShiftResultDto
import com.minierp.core.mes.production.mapper.ProductionResultMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Service
class ProductionResultService(
    private val productionResultMapper: ProductionResultMapper,
) {

    /** 다시 계산한 실적을 교대마다 넣거나 고친다. 이미 있는 줄은 수량만 바뀐다. */
    @Transactional
    fun save(
        workOrderId: Long,
        results: List<ShiftResultDto>,
    ) {
        results.forEach {
            productionResultMapper.mergeProductionResult(
                ProductionResult(
                    workOrderId = workOrderId,
                    shiftId = it.shiftId,
                    cycleCount = it.cycleCount,
                    producedQty = it.producedQty,
                    defectQty = it.defectQty,
                    goodQty = it.goodQty,
                    // 새로 넣는 줄의 상태다. 있는 줄의 상태와 마감한 시각은 고치지 않는다
                    status = ResultStatus.OPEN,
                    closedAt = null,
                ),
            )
        }
    }

    /** 작업지시 하나의 실적. 교대의 번호 순서다. */
    @Transactional(readOnly = true)
    fun findByWorkOrderId(workOrderId: Long): List<ProductionResult> = productionResultMapper.findByWorkOrderId(workOrderId)

    /** 마감된 실적을 다시 계산한 값으로 고친다. 마감은 그대로 둔다. 재고는 부르는 쪽이 정정으로 맞춘다(RES-08). */
    @Transactional
    fun correct(
        workOrderId: Long,
        result: ShiftResultDto,
    ) {
        val correctedCount = productionResultMapper.correctClosedResult(
            ProductionResult(
                workOrderId = workOrderId,
                shiftId = result.shiftId,
                cycleCount = result.cycleCount,
                producedQty = result.producedQty,
                defectQty = result.defectQty,
                goodQty = result.goodQty,
                // 고치는 문장은 상태와 마감한 시각을 쓰지 않는다
                status = ResultStatus.CLOSED,
                closedAt = null,
            ),
        )
        // 고친 줄이 없는데 재고를 정정하면 실적과 재고가 어긋난다. 작업지시를 잠근 채라 여기에 오면 숫자가 이미 틀린 것이다
        check(correctedCount == 1) { "마감된 실적을 고치지 못했다: 작업지시 $workOrderId, 교대 ${result.shiftId}" }
    }

    /** 열린 실적 하나를 마감한다. 이미 마감되어 있었으면 거짓이다. 재고에 두 번 넣지 않으려면 이 값을 본다. */
    @Transactional
    fun close(
        workOrderId: Long,
        shiftId: Long,
        closedAt: LocalDateTime,
    ): Boolean = productionResultMapper.closeProductionResult(workOrderId, shiftId, closedAt) == 1

    /** 생산오더의 작업지시들에서 마감된 양품의 합. */
    @Transactional(readOnly = true)
    fun sumClosedGoodQty(productionOrderId: Long): Long = productionResultMapper.sumClosedGoodQty(productionOrderId) ?: 0

    /** 생산오더의 작업지시들에서 마감된 것과 열린 것을 모두 더한 양품 합. 모자란 것을 이어 붙일 때 본다. */
    @Transactional(readOnly = true)
    fun sumGoodQty(productionOrderId: Long): Long = productionResultMapper.sumGoodQty(productionOrderId) ?: 0
}
