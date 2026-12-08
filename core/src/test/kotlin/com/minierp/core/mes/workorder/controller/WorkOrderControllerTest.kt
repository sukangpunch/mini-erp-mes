package com.minierp.core.mes.workorder.controller

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.erp.planning.domain.ProductionOrder
import com.minierp.core.erp.planning.domain.ProductionOrderStatus
import com.minierp.core.erp.planning.mapper.ProductionOrderMapper
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.stock.fixture.StockFixture
import com.minierp.core.mes.workorder.domain.WorkOrder
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.mapper.WorkOrderMapper
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.test.web.servlet.assertj.MockMvcTester
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 작업지시 목록 API를 실제 Oracle에서 확인한다. MES 화면이 계획이 만든 작업지시를 본다.
 * 테스트가 넣은 줄은 테스트가 끝날 때 되돌아간다(@Transactional).
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class WorkOrderControllerTest {

    @Autowired
    lateinit var mvc: MockMvcTester

    @Autowired
    lateinit var salesOrderService: SalesOrderService

    @Autowired
    lateinit var productionOrderMapper: ProductionOrderMapper

    @Autowired
    lateinit var workOrderMapper: WorkOrderMapper

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var stockFixture: StockFixture

    private var productionOrderId: Long = 0
    private var eq03: Long = 0
    private var m01: Long = 0

    @BeforeEach
    fun `생산오더 하나와 설비, 금형을 넣는다`() {
        val finishedId = masterFixture.완제품("F-LH")
        val semiId = masterFixture.반제품("S-LH")
        val line = NewSalesOrderLineDto(finishedId, "F-LH", 100, LocalDate.of(2026, 11, 27))
        val orderNo = salesOrderService.register(NewSalesOrderDto(masterFixture.고객("A사"), null, at(20, 9), listOf(line))).orderNo
        productionOrderId = productionOrderMapper.findNextProductionOrderId()
        productionOrderMapper.insertProductionOrder(
            ProductionOrder(
                productionOrderId, "PO-20261123-$productionOrderId", stockFixture.수주_줄의_번호(orderNo), null,
                semiId, 100, 104, LocalDate.of(2026, 11, 27), ProductionOrderStatus.PLANNED,
            ),
        )
        eq03 = masterFixture.사출기("eq03")
        m01 = masterFixture.금형("M-01", semiId)
        masterFixture.금형을_올릴_수_있다(m01, eq03)
        masterFixture.근무_달력(day(23), day(30))
    }

    @Nested
    @DisplayName("GET /api/mes/work-orders - 작업지시 목록을 읽는다")
    inner class GetPage {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `목록을 읽으면 시작이 늦은 것부터 쪽을 나눠 설비, 금형, 품목과 함께 돌려준다`() {
                // given: 24일, 25일, 26일의 작업지시
                val first = insert(at(24, 6), at(24, 12), day(24), WorkOrderStatus.CLOSED)
                val second = insert(at(25, 6), at(25, 12), day(25), WorkOrderStatus.RUNNING)
                val third = insert(at(26, 6), at(26, 12), day(26), WorkOrderStatus.RELEASED)

                // when
                val firstPage = mvc.get().uri("/api/mes/work-orders?page=0&size=2").exchange()
                val secondPage = mvc.get().uri("/api/mes/work-orders?page=1&size=2").exchange()

                // then
                assertThat(firstPage).hasStatusOk()
                assertThat(firstPage).bodyJson().extractingPath("$.items[*].workOrderNo").asArray()
                    .containsExactly(third.workOrderNo, second.workOrderNo)
                assertThat(firstPage).bodyJson().extractingPath("$.total").isEqualTo(3)
                assertThat(firstPage).bodyJson().extractingPath("$.items[0].equipmentCode").isEqualTo("eq03")
                assertThat(firstPage).bodyJson().extractingPath("$.items[0].moldCode").isEqualTo("M-01")
                assertThat(firstPage).bodyJson().extractingPath("$.items[0].itemCode").isEqualTo("S-LH")
                assertThat(firstPage).bodyJson().extractingPath("$.items[0].workDate").isEqualTo("2026-11-26")
                assertThat(firstPage).bodyJson().extractingPath("$.items[0].plannedQty").isEqualTo(100)
                assertThat(firstPage).bodyJson().extractingPath("$.items[0].plannedStartAt").isEqualTo("2026-11-26T06:00:00")
                assertThat(firstPage).bodyJson().extractingPath("$.items[0].status").isEqualTo("RELEASED")
                assertThat(secondPage).bodyJson().extractingPath("$.items[*].workOrderNo").asArray()
                    .containsExactly(first.workOrderNo)
            }

            @Test
            fun `작업지시가 없으면 빈 목록을 돌려준다`() {
                // given: 생산오더만 있고 작업지시는 없다

                // when
                val result = mvc.get().uri("/api/mes/work-orders").exchange()

                // then
                assertThat(result).hasStatusOk()
                assertThat(result).bodyJson().extractingPath("$.items").asArray().isEmpty()
                assertThat(result).bodyJson().extractingPath("$.total").isEqualTo(0)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `쪽의 크기가 범위를 벗어나면 400 과 INVALID_REQUEST 로 거절한다`() {
                // given: 생산오더와 설비, 금형은 @BeforeEach 에서 넣는다

                // when
                val tooBig = mvc.get().uri("/api/mes/work-orders?size=101").exchange()
                val tooSmall = mvc.get().uri("/api/mes/work-orders?size=0").exchange()
                val negativePage = mvc.get().uri("/api/mes/work-orders?page=-1").exchange()

                // then
                assertThat(tooSmall).hasStatus(HttpStatus.BAD_REQUEST)
                assertThat(tooSmall).bodyJson().extractingPath("$.code").isEqualTo("INVALID_REQUEST")
                assertThat(tooSmall).bodyJson().extractingPath("$.details").asArray().containsExactly("size: 1 이상이어야 합니다")
                assertThat(tooBig).hasStatus(HttpStatus.BAD_REQUEST)
                assertThat(tooBig).bodyJson().extractingPath("$.code").isEqualTo("INVALID_REQUEST")
                assertThat(tooBig).bodyJson().extractingPath("$.details").asArray().containsExactly("size: 100 이하여야 합니다")
                assertThat(negativePage).hasStatus(HttpStatus.BAD_REQUEST)
                assertThat(negativePage).bodyJson().extractingPath("$.code").isEqualTo("INVALID_REQUEST")
                assertThat(negativePage).bodyJson().extractingPath("$.details").asArray().containsExactly("page: 0 이상이어야 합니다")
            }
        }
    }

    private fun insert(
        startAt: LocalDateTime,
        endAt: LocalDateTime,
        workDate: LocalDate,
        status: WorkOrderStatus,
    ): WorkOrder {
        val id = workOrderMapper.findNextWorkOrderIds(1).single()
        val workOrder = WorkOrder(id, "WO-${workDate.toString().replace("-", "")}-$id", productionOrderId, eq03, m01, workDate, 1, 100, startAt, endAt, status)
        workOrderMapper.insertWorkOrders(listOf(workOrder))
        return workOrder
    }

    companion object {
        private fun day(dayOfMonth: Int): LocalDate = LocalDate.of(2026, 11, dayOfMonth)

        private fun at(
            dayOfMonth: Int,
            hour: Int,
        ): LocalDateTime = LocalDateTime.of(2026, 11, dayOfMonth, hour, 0)
    }
}
