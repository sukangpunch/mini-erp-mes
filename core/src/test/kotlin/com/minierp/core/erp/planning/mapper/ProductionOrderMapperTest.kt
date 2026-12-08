package com.minierp.core.erp.planning.mapper

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.erp.planning.domain.ProductionOrder
import com.minierp.core.erp.planning.domain.ProductionOrderStatus
import com.minierp.core.erp.planning.fixture.PlanningFixture
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.stock.fixture.StockFixture
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.tuple
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.LocalDateTime

/** 생산오더를 넣는 SQL 을 실제 Oracle 에서 확인한다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class ProductionOrderMapperTest {

    @Autowired
    lateinit var productionOrderMapper: ProductionOrderMapper

    @Autowired
    lateinit var salesOrderService: SalesOrderService

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var stockFixture: StockFixture

    @Autowired
    lateinit var planningFixture: PlanningFixture

    private var finishedId: Long = 0
    private var semiId: Long = 0
    private var lineId: Long = 0
    private lateinit var orderNo: String

    @BeforeEach
    fun `수주 줄 하나를 넣는다`() {
        finishedId = masterFixture.완제품("F-LH")
        semiId = masterFixture.반제품("S-LH")
        val line = NewSalesOrderLineDto(finishedId, "F-LH", 100, DUE_DATE)
        orderNo = salesOrderService.register(NewSalesOrderDto(masterFixture.고객("A사"), null, ORDERED_AT, listOf(line))).orderNo
        lineId = stockFixture.수주_줄의_번호(orderNo)
    }

    @Nested
    @DisplayName("findNextProductionOrderId - 생산오더의 번호를 받는다")
    inner class FindNextProductionOrderId {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `한 트랜잭션에서 부를 때마다 더 큰 번호를 받는다`() {
                // given: 따로 준비할 것이 없다

                // when: 수주 줄 하나에 조립과 사출의 생산오더가 이어서 생긴다
                val first = productionOrderMapper.findNextProductionOrderId()
                val second = productionOrderMapper.findNextProductionOrderId()

                // then
                assertThat(second).isGreaterThan(first)
            }
        }
    }

    @Nested
    @DisplayName("insertProductionOrder - 생산오더를 넣는다")
    inner class InsertProductionOrder {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `사출의 생산오더는 그것을 쓰는 조립의 생산오더를 가리킨다`() {
                // given
                val assembly = productionOrder(finishedId, requiredQty = 100, plannedQty = 100, parentId = null)
                val molding = productionOrder(semiId, requiredQty = 100, plannedQty = 104, parentId = assembly.productionOrderId)

                // when
                productionOrderMapper.insertProductionOrder(assembly)
                productionOrderMapper.insertProductionOrder(molding)

                // then
                assertThat(planningFixture.생산오더들())
                    .extracting("orderNo", "lineNo", "itemCode", "requiredQty", "plannedQty", "status", "parentItemCode")
                    .containsExactly(
                        tuple(orderNo, 1L, "F-LH", 100L, 100L, "PLANNED", null),
                        tuple(orderNo, 1L, "S-LH", 100L, 104L, "PLANNED", "F-LH"),
                    )
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 수주 줄을 가리키면 외래 키에 걸린다`() {
                // given
                val orphan = productionOrder(finishedId, requiredQty = 100, plannedQty = 100, parentId = null).copy(salesOrderLineId = 999_999_999)

                // when & then
                assertThatThrownBy { productionOrderMapper.insertProductionOrder(orphan) }
                    .isInstanceOf(DataIntegrityViolationException::class.java)
            }
        }
    }

    @Nested
    @DisplayName("updateStatus - 생산오더의 상태를 바꾼다")
    inner class UpdateStatus {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `지금 상태가 맞으면 바꾸고 1을, 다르면 바꾸지 않고 0을 돌려준다`() {
                // given
                val productionOrder = productionOrder(semiId, requiredQty = 100, plannedQty = 104, parentId = null)
                productionOrderMapper.insertProductionOrder(productionOrder)
                val id = productionOrder.productionOrderId

                // when: 계획된 것을 진행 중으로 두 번 바꾼다
                val first = productionOrderMapper.updateStatus(id, ProductionOrderStatus.PLANNED, ProductionOrderStatus.IN_PROGRESS)
                val second = productionOrderMapper.updateStatus(id, ProductionOrderStatus.PLANNED, ProductionOrderStatus.IN_PROGRESS)

                // then
                assertThat(first).isEqualTo(1)
                assertThat(second).isZero()
                assertThat(planningFixture.생산오더들()).extracting("status").containsExactly("IN_PROGRESS")
            }
        }
    }

    @Nested
    @DisplayName("findById - 생산오더 하나를 읽는다")
    inner class FindById {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `있으면 그 생산오더를 돌려준다`() {
                // given
                val productionOrder = productionOrder(semiId, requiredQty = 100, plannedQty = 104, parentId = null)
                productionOrderMapper.insertProductionOrder(productionOrder)

                // when & then
                assertThat(productionOrderMapper.findById(productionOrder.productionOrderId)).isEqualTo(productionOrder)
            }

            @Test
            fun `없으면 null 이다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThat(productionOrderMapper.findById(-1)).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findByIdForUpdate - 생산오더 하나를 잠그고 읽는다")
    inner class FindByIdForUpdate {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `있으면 잠그고 그 생산오더를 돌려준다`() {
                // given: 잠금이 다른 트랜잭션을 기다리게 하는지는 WorkOrderResultFacadeConcurrencyTest 가 본다
                val productionOrder = productionOrder(semiId, requiredQty = 100, plannedQty = 104, parentId = null)
                productionOrderMapper.insertProductionOrder(productionOrder)

                // when & then
                assertThat(productionOrderMapper.findByIdForUpdate(productionOrder.productionOrderId)).isEqualTo(productionOrder)
            }

            @Test
            fun `없으면 null 이다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThat(productionOrderMapper.findByIdForUpdate(-1)).isNull()
            }
        }
    }

    private fun productionOrder(
        itemId: Long,
        requiredQty: Long,
        plannedQty: Long,
        parentId: Long?,
    ): ProductionOrder {
        val id = productionOrderMapper.findNextProductionOrderId()
        return ProductionOrder(id, "PO-20261123-$id", lineId, parentId, itemId, requiredQty, plannedQty, DUE_DATE, ProductionOrderStatus.PLANNED)
    }

    companion object {
        private val ORDERED_AT: LocalDateTime = LocalDateTime.of(2026, 11, 20, 9, 0)
        private val DUE_DATE: LocalDate = LocalDate.of(2026, 11, 27)
    }
}
