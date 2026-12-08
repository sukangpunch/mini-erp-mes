package com.minierp.core.erp.shipment.mapper

import com.minierp.core.erp.shipment.domain.Shipment
import org.apache.ibatis.annotations.Mapper

@Mapper
interface ShipmentMapper {

    /** 출하의 번호를 시퀀스에서 먼저 받는다. 출하 번호를 이 번호로 만든다. */
    fun findNextShipmentId(): Long

    fun insertShipment(shipment: Shipment)
}
