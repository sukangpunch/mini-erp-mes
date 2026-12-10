package com.minierp.core.flow.dto.internal

import com.minierp.core.erp.shipment.dto.internal.ShipmentResultDto
import com.minierp.core.gameclock.dto.internal.DueJobDto

/**
 * 확인을 기다리는 경계의 일이 한 것. 카드에 보인다(CNF-01). 저장하지 않고 core 가 쥐고 있으므로 core 를 다시 켜면 없다.
 *
 * @param plan 계획이면 그 결과. 출하면 null 이다
 * @param shipment 출하면 그 결과. 계획이면 null 이다
 */
data class ConfirmationDetailDto(
    val job: DueJobDto,
    val plan: PlanningResultDto?,
    val shipment: ShipmentResultDto?,
)
