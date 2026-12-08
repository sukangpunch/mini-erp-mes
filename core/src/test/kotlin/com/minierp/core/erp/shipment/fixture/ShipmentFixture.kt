package com.minierp.core.erp.shipment.fixture

import org.springframework.stereotype.Component

/** 출하의 결과를 읽는 준비 코드. 출하는 테스트가 입구를 불러 만든다. */
@Component
class ShipmentFixture(
    private val mapper: ShipmentFixtureMapper,
) {

    /** 출하 전부. 넣은 순서다. */
    fun 출하들(): List<ShipmentRow> = mapper.findShipments()

    fun 수주_줄의_상태(
        orderNo: String,
        lineNo: Long = 1,
    ): String = mapper.findLineStatus(orderNo, lineNo)
}
