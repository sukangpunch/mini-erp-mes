package com.minierp.core.erp.shipment.mapper

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.shipment.domain.Shipment
import com.minierp.core.erp.shipment.dto.internal.ShipmentSummaryDto
import com.minierp.core.erp.shipment.fixture.ShipmentFixture
import com.minierp.core.erp.stock.fixture.StockFixture
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.tuple
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.dao.DuplicateKeyException
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.LocalDateTime

/** 출하 매퍼의 SQL 을 실제 Oracle 에서 확인한다. 넣은 줄은 테스트가 끝날 때 되돌아간다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class ShipmentMapperTest {

    @Autowired
    lateinit var shipmentMapper: ShipmentMapper

    @Autowired
    lateinit var salesOrderService: SalesOrderService

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var stockFixture: StockFixture

    @Autowired
    lateinit var shipmentFixture: ShipmentFixture

    @Nested
    @DisplayName("findNextShipmentId - 출하의 번호를 시퀀스에서 받는다")
    inner class FindNextShipmentId {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `한 트랜잭션에서 부를 때마다 더 큰 번호를 받는다`() {
                // given: 사이에 다른 문장 없이 두 번 부른다. MyBatis 의 캐시가 앞의 번호를 돌려주면 안 된다

                // when
                val first = shipmentMapper.findNextShipmentId()
                val second = shipmentMapper.findNextShipmentId()

                // then
                assertThat(second).isGreaterThan(first)
            }
        }
    }

    @Nested
    @DisplayName("insertShipment - 출하를 넣는다")
    inner class InsertShipment {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `넣은 출하를 읽으면 같은 내용이다`() {
                // given
                val orderNo = registerOrder()

                // when
                shipmentMapper.insertShipment(shipment(orderNo, "SH-20261204-000001"))

                // then
                assertThat(shipmentFixture.출하들()).extracting("orderNo", "lineNo", "shipmentNo", "qty")
                    .containsExactly(tuple(orderNo, 1L, "SH-20261204-000001", 100L))
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `같은 출하 번호는 받지 않는다`() {
                // given
                val orderNo = registerOrder()
                shipmentMapper.insertShipment(shipment(orderNo, "SH-20261204-000001"))

                // when & then
                assertThatThrownBy { shipmentMapper.insertShipment(shipment(orderNo, "SH-20261204-000001")) }
                    .isInstanceOf(DuplicateKeyException::class.java)
            }

            @Test
            fun `없는 수주 줄을 가리키면 외래 키에 걸린다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertThatThrownBy {
                    shipmentMapper.insertShipment(Shipment(shipmentMapper.findNextShipmentId(), "SH-20261204-000009", 999_999_999, 100, SHIPPED_AT))
                }.isInstanceOf(DataIntegrityViolationException::class.java)
            }
        }
    }

    @Nested
    @DisplayName("findShipmentSummaries - 출하 목록의 한 쪽을 읽는다")
    inner class FindShipmentSummaries {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `최근에 보낸 것부터 수주 줄과 품목을 붙여 읽고 건너뛸 수와 크기를 지킨다`() {
                // given: INV-04-1. 같은 수주 줄을 12-03, 12-04, 12-05 에 나눠 보냈다
                val orderNo = registerOrder()
                shipmentMapper.insertShipment(shipment(orderNo, "SH-20261203-000001", SHIPPED_AT.minusDays(1)))
                shipmentMapper.insertShipment(shipment(orderNo, "SH-20261205-000003", SHIPPED_AT.plusDays(1)))
                shipmentMapper.insertShipment(shipment(orderNo, "SH-20261204-000002", SHIPPED_AT))

                // when: 한 쪽 2건씩, 둘째 쪽
                val first = shipmentMapper.findShipmentSummaries(offset = 0, size = 2)
                val second = shipmentMapper.findShipmentSummaries(offset = 2, size = 2)

                // then
                assertThat(first).extracting("shipmentNo").containsExactly("SH-20261205-000003", "SH-20261204-000002")
                assertThat(second).containsExactly(
                    ShipmentSummaryDto("SH-20261203-000001", orderNo, 1, "F-LH", "사이드 몰딩 LH", 100, SHIPPED_AT.minusDays(1)),
                )
                assertThat(shipmentMapper.countShipments()).isEqualTo(3)
            }

            @Test
            fun `보낸 것이 없으면 빈 목록과 0 을 돌려준다`() {
                // given: INV-04-2. 따로 준비할 것이 없다. 다른 테스트의 출하는 되돌아갔다

                // when & then
                assertThat(shipmentMapper.findShipmentSummaries(offset = 0, size = 20)).isEmpty()
                assertThat(shipmentMapper.countShipments()).isZero()
            }
        }
    }

    private fun registerOrder(): String {
        val line = NewSalesOrderLineDto(masterFixture.완제품("F-LH"), "F-LH", 100, LocalDate.of(2026, 12, 4))
        return salesOrderService.register(NewSalesOrderDto(masterFixture.고객("A사"), null, LocalDateTime.of(2026, 11, 20, 9, 0), listOf(line))).orderNo
    }

    private fun shipment(
        orderNo: String,
        shipmentNo: String,
        shippedAt: LocalDateTime = SHIPPED_AT,
    ) = Shipment(shipmentMapper.findNextShipmentId(), shipmentNo, stockFixture.수주_줄의_번호(orderNo), 100, shippedAt)

    companion object {
        private val SHIPPED_AT: LocalDateTime = LocalDateTime.of(2026, 12, 4, 10, 0)
    }
}
