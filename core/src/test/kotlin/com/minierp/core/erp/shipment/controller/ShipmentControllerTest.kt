package com.minierp.core.erp.shipment.controller

import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.shipment.domain.Shipment
import com.minierp.core.erp.shipment.mapper.ShipmentMapper
import com.minierp.core.erp.stock.fixture.StockFixture
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.test.web.servlet.assertj.MockMvcTester
import org.springframework.test.web.servlet.assertj.MvcTestResultAssert
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 출하 목록 API를 입구에서 끝까지 실제 Oracle 에서 확인한다(INV-04).
 * 테스트가 넣은 줄은 테스트가 끝날 때 되돌아간다(@Transactional).
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ShipmentControllerTest {

    @Autowired
    lateinit var mvc: MockMvcTester

    @Autowired
    lateinit var shipmentMapper: ShipmentMapper

    @Autowired
    lateinit var salesOrderService: SalesOrderService

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var stockFixture: StockFixture

    @Nested
    @DisplayName("GET /api/erp/shipments - 출하 목록을 본다")
    inner class GetPage {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `최근에 보낸 것부터 수주 줄과 품목 이름을 붙여 쪽을 나눠 돌려준다`() {
                // given: INV-04-1. 12-03 과 12-04 에 같은 수주 줄을 보냈다
                val orderNo = registerOrder()
                ship(orderNo, "SH-20261203-000001", SHIPPED_AT)
                ship(orderNo, "SH-20261204-000002", SHIPPED_AT.plusDays(1))

                // when
                val first = mvc.get().uri("/api/erp/shipments?page=0&size=1").exchange()
                val second = mvc.get().uri("/api/erp/shipments?page=1&size=1").exchange()

                // then
                assertThat(first).hasStatusOk()
                assertThat(first).bodyJson().extractingPath("$.items[*].shipmentNo").asArray().containsExactly("SH-20261204-000002")
                assertThat(first).bodyJson().extractingPath("$.total").isEqualTo(2)
                val json = assertThat(second).bodyJson()
                json.extractingPath("$.items[0].shipmentNo").isEqualTo("SH-20261203-000001")
                json.extractingPath("$.items[0].orderNo").isEqualTo(orderNo)
                json.extractingPath("$.items[0].lineNo").isEqualTo(1)
                json.extractingPath("$.items[0].itemCode").isEqualTo("F-BM1-LH")
                json.extractingPath("$.items[0].itemName").isEqualTo("벨트라인 몰딩 LH")
                json.extractingPath("$.items[0].qty").isEqualTo(100)
                json.extractingPath("$.items[0].shippedAt").isEqualTo("2026-12-03T06:00:00")
            }

            @Test
            fun `보낸 것이 없으면 빈 쪽을 돌려준다`() {
                // given: INV-04-2. 따로 준비할 것이 없다

                // when
                val result = mvc.get().uri("/api/erp/shipments").exchange()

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
            fun `쪽 번호나 크기가 범위를 벗어나면 받지 않는다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                val tooBig = mvc.get().uri("/api/erp/shipments?size=101").exchange()
                assertThat(tooBig).isInvalidRequest()
                assertThat(tooBig).bodyJson().extractingPath("$.details").asArray().containsExactly("size: 100 이하여야 합니다")

                val negativePage = mvc.get().uri("/api/erp/shipments?page=-1").exchange()
                assertThat(negativePage).isInvalidRequest()
                assertThat(negativePage).bodyJson().extractingPath("$.details").asArray().containsExactly("page: 0 이상이어야 합니다")
            }
        }
    }

    private fun registerOrder(): String {
        val line = NewSalesOrderLineDto(masterFixture.완제품("F-BM1-LH", "벨트라인 몰딩 LH"), "F-BM1-LH", 100, LocalDate.of(2026, 12, 3))
        return salesOrderService.register(NewSalesOrderDto(masterFixture.고객("A사"), null, LocalDateTime.of(2026, 12, 1, 4, 30), listOf(line))).orderNo
    }

    private fun ship(
        orderNo: String,
        shipmentNo: String,
        shippedAt: LocalDateTime,
    ) {
        shipmentMapper.insertShipment(Shipment(shipmentMapper.findNextShipmentId(), shipmentNo, stockFixture.수주_줄의_번호(orderNo), 100, shippedAt))
    }

    private fun MvcTestResultAssert.isInvalidRequest() {
        hasStatus(HttpStatus.BAD_REQUEST)
        bodyJson().extractingPath("$.code").isEqualTo("INVALID_REQUEST")
    }

    companion object {
        private val SHIPPED_AT: LocalDateTime = LocalDateTime.of(2026, 12, 3, 6, 0)
    }
}
