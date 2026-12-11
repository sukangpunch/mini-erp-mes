package com.minierp.core.erp.shipment.service

import com.minierp.core.erp.shipment.domain.Shipment
import com.minierp.core.erp.shipment.dto.internal.ShipmentSummaryDto
import com.minierp.core.erp.shipment.dto.response.ShipmentPageResponse
import com.minierp.core.erp.shipment.dto.response.ShipmentSummaryResponse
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

    @Nested
    @DisplayName("getPage - 출하 목록의 한 쪽을 읽는다")
    inner class GetPage {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `쪽 번호와 크기로 건너뛸 수를 정해 읽고 전체 수와 함께 돌려준다`() {
                // given: INV-04-1. 셋째 쪽(0 부터 2)을 20건씩
                val summary = ShipmentSummaryDto("SH-20261203-000001", "SO-20261201-000001", 1, "F-BM1-LH", "벨트라인 몰딩 LH", 100, SHIPPED_AT)
                every { shipmentMapper.findShipmentSummaries(40, 20) } returns listOf(summary)
                every { shipmentMapper.countShipments() } returns 41

                // when
                val page = shipmentService.getPage(page = 2, size = 20)

                // then
                assertThat(page).isEqualTo(
                    ShipmentPageResponse(
                        items = listOf(
                            ShipmentSummaryResponse("SH-20261203-000001", "SO-20261201-000001", 1, "F-BM1-LH", "벨트라인 몰딩 LH", 100, SHIPPED_AT),
                        ),
                        page = 2,
                        size = 20,
                        total = 41,
                    ),
                )
            }
        }
    }

    companion object {
        private val SHIPPED_AT: LocalDateTime = LocalDateTime.of(2026, 12, 4, 10, 0)
    }
}
