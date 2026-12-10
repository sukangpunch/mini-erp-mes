package com.minierp.core.flow.dto.internal

import com.minierp.core.erp.shipment.dto.internal.ShipmentResultDto
import com.minierp.core.gameclock.dto.internal.DueJobDto

/**
 * 확인을 기다리는 일의 카드(CNF-01).
 *
 * @param message 그 일이 남긴 말. core 를 다시 켜 자세한 것을 잃어도 이것은 DB 에 있다
 * @param plan 계획이면 그 결과. 출하거나 core 를 다시 켰으면 null 이다
 * @param shipment 출하면 그 결과. 계획이거나 core 를 다시 켰으면 null 이다
 * @param workOrders 확인하면 설비로 갈 작업지시. 계획일 때만 있다
 */
data class ConfirmationDto(
    val job: DueJobDto,
    val message: String?,
    val plan: PlanningResultDto?,
    val shipment: ShipmentResultDto?,
    val workOrders: List<ConfirmationWorkOrderDto>,
)
