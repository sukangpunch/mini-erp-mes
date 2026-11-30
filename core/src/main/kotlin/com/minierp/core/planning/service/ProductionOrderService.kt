package com.minierp.core.planning.service

import com.minierp.core.planning.domain.ProductionOrder
import com.minierp.core.planning.domain.ProductionOrderStatus
import com.minierp.core.planning.dto.internal.NewProductionOrderDto
import com.minierp.core.planning.mapper.ProductionOrderMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Service
class ProductionOrderService(
    private val productionOrderMapper: ProductionOrderMapper,
) {

    /** 생산오더를 만들고 그 번호(식별자)를 돌려준다. 사출의 생산오더가 조립의 것을 가리킬 때 쓴다. */
    @Transactional
    fun create(
        newProductionOrder: NewProductionOrderDto,
        plannedOn: LocalDate,
    ): Long {
        val productionOrderId = productionOrderMapper.findNextProductionOrderId()

        productionOrderMapper.insertProductionOrder(
            ProductionOrder(
                productionOrderId = productionOrderId,
                productionOrderNo = productionOrderNoOf(plannedOn, productionOrderId),
                salesOrderLineId = newProductionOrder.salesOrderLineId,
                parentProductionOrderId = newProductionOrder.parentProductionOrderId,
                itemId = newProductionOrder.itemId,
                requiredQty = newProductionOrder.requiredQty,
                plannedQty = newProductionOrder.plannedQty,
                dueDate = newProductionOrder.dueDate,
                status = ProductionOrderStatus.PLANNED,
            ),
        )
        return productionOrderId
    }

    /** 계획된 생산오더를 진행 중으로 바꾼다. 이미 진행 중이면 아무것도 하지 않는다. */
    @Transactional
    fun markInProgress(productionOrderId: Long) {
        productionOrderMapper.updateStatus(productionOrderId, ProductionOrderStatus.PLANNED, ProductionOrderStatus.IN_PROGRESS)
    }

    // 생산오더 번호 = PO-계획한 날-순번
    private fun productionOrderNoOf(
        plannedOn: LocalDate,
        productionOrderId: Long,
    ) = "$PRODUCTION_ORDER_NO_PREFIX-${plannedOn.format(PRODUCTION_ORDER_NO_DATE)}-" +
        productionOrderId.toString().padStart(PRODUCTION_ORDER_NO_SEQ_LENGTH, '0')

    companion object {
        private const val PRODUCTION_ORDER_NO_PREFIX = "PO"
        private const val PRODUCTION_ORDER_NO_SEQ_LENGTH = 6
        private val PRODUCTION_ORDER_NO_DATE: DateTimeFormatter = DateTimeFormatter.BASIC_ISO_DATE
    }
}
