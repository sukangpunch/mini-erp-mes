package com.minierp.core.erp.shipment.service

import com.minierp.core.erp.shipment.domain.Shipment
import com.minierp.core.erp.shipment.dto.response.ShipmentPageResponse
import com.minierp.core.erp.shipment.dto.response.ShipmentSummaryResponse
import com.minierp.core.erp.shipment.mapper.ShipmentMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Service
class ShipmentService(
    private val shipmentMapper: ShipmentMapper,
) {

    /** 출하를 넣고 돌려준다. 재고를 내보내고 수주 줄을 납품 완료로 바꾸는 것과 같은 트랜잭션에서 부른다. */
    @Transactional
    fun create(
        salesOrderLineId: Long,
        qty: Long,
        shippedAt: LocalDateTime,
    ): Shipment {
        val shipmentId = shipmentMapper.findNextShipmentId()
        val shipment = Shipment(shipmentId, shipmentNoOf(shippedAt, shipmentId), salesOrderLineId, qty, shippedAt)
        shipmentMapper.insertShipment(shipment)
        return shipment
    }

    @Transactional(readOnly = true)
    fun getPage(
        page: Int,
        size: Int,
    ): ShipmentPageResponse = ShipmentPageResponse(
        items = shipmentMapper.findShipmentSummaries(page.toLong() * size, size).map(ShipmentSummaryResponse::from),
        page = page,
        size = size,
        total = shipmentMapper.countShipments(),
    )

    // 출하 번호 = SH-보낸 날-순번
    private fun shipmentNoOf(
        shippedAt: LocalDateTime,
        shipmentId: Long,
    ) = "$SHIPMENT_NO_PREFIX-${shippedAt.format(SHIPMENT_NO_DATE)}-" + shipmentId.toString().padStart(SHIPMENT_NO_SEQ_LENGTH, '0')

    companion object {
        private const val SHIPMENT_NO_PREFIX = "SH"
        private const val SHIPMENT_NO_SEQ_LENGTH = 6
        private val SHIPMENT_NO_DATE: DateTimeFormatter = DateTimeFormatter.BASIC_ISO_DATE
    }
}
