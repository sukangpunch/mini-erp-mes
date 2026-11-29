package com.minierp.core.planning.service

import com.minierp.core.planning.domain.ProductionOrder
import com.minierp.core.planning.domain.ProductionOrderStatus
import com.minierp.core.planning.dto.internal.NewProductionOrderDto
import com.minierp.core.planning.mapper.ProductionOrderMapper
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** 생산오더 서비스의 로직을 매퍼 없이 확인한다. SQL 은 ProductionOrderMapperTest 가 본다. */
class ProductionOrderServiceUnitTest {

    private val productionOrderMapper = mockk<ProductionOrderMapper>()
    private val productionOrderService = ProductionOrderService(productionOrderMapper)

    @Nested
    @DisplayName("create - 생산오더를 만든다")
    inner class Create {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `번호는 계획한 날과 순번으로 매기고 PLANNED 로 넣은 뒤 받은 번호를 돌려준다`() {
                // given
                val saved = slot<ProductionOrder>()
                every { productionOrderMapper.findNextProductionOrderId() } returns 12
                every { productionOrderMapper.insertProductionOrder(capture(saved)) } just runs
                val newProductionOrder = NewProductionOrderDto(
                    salesOrderLineId = 7,
                    parentProductionOrderId = 11,
                    itemId = 20,
                    requiredQty = 100,
                    plannedQty = 104,
                    dueDate = LocalDate.of(2026, 11, 27),
                )

                // when
                val productionOrderId = productionOrderService.create(newProductionOrder, plannedOn = LocalDate.of(2026, 11, 23))

                // then
                assertThat(productionOrderId).isEqualTo(12)
                assertThat(saved.captured).isEqualTo(
                    ProductionOrder(
                        productionOrderId = 12,
                        productionOrderNo = "PO-20261123-000012",
                        salesOrderLineId = 7,
                        parentProductionOrderId = 11,
                        itemId = 20,
                        requiredQty = 100,
                        plannedQty = 104,
                        dueDate = LocalDate.of(2026, 11, 27),
                        status = ProductionOrderStatus.PLANNED,
                    ),
                )
            }
        }
    }
}
