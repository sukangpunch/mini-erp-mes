package com.minierp.core.erp.shipment.service

import com.minierp.core.erp.shipment.domain.Shipment
import com.minierp.core.erp.shipment.mapper.ShipmentMapper
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

/** 출하 서비스의 로직을 매퍼 없이 확인한다. SQL 이 맞는지는 ShipmentMapperTest 가 본다. */
class ShipmentServiceUnitTest {

    private val shipmentMapper = mockk<ShipmentMapper>()
    private val shipmentService = ShipmentService(shipmentMapper)

    @Nested
    @DisplayName("create - 출하를 넣는다")
    inner class Create {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `보낸 날짜와 번호로 출하 번호를 매겨 넣고 돌려준다`() {
                // given
                every { shipmentMapper.findNextShipmentId() } returns 31
                every { shipmentMapper.insertShipment(any()) } just runs

                // when
                val shipment = shipmentService.create(salesOrderLineId = 7, qty = 100, shippedAt = SHIPPED_AT)

                // then
                val expected = Shipment(31, "SH-20261204-000031", 7, 100, SHIPPED_AT)
                assertThat(shipment).isEqualTo(expected)
                verify(exactly = 1) { shipmentMapper.insertShipment(expected) }
            }
        }
    }

    companion object {
        private val SHIPPED_AT: LocalDateTime = LocalDateTime.of(2026, 12, 4, 10, 0)
    }
}
