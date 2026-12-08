package com.minierp.core.flow.dto.response

import com.minierp.core.flow.dto.internal.ConfirmationDto
import com.minierp.core.gameclock.domain.JobType
import java.time.LocalDateTime

/**
 * 확인을 기다리는 일의 카드(CNF-01). 계획이면 planned, skipped, workOrders 를, 출하면 shipped, short, failed 를 채운다.
 * core 를 다시 켜면 줄의 자세한 것은 비고 message 만 남는다.
 */
data class ConfirmationResponse(
    val jobType: JobType,
    val dueAt: LocalDateTime,
    val message: String?,
    val planned: List<PlannedLineResponse>,
    val skipped: List<ProblemLineResponse>,
    val shipped: List<ShippedLineResponse>,
    val short: List<ShortLineResponse>,
    val failed: List<ProblemLineResponse>,
    val workOrders: List<ConfirmationWorkOrderResponse>,
) {
    companion object {
        fun from(confirmation: ConfirmationDto): ConfirmationResponse {
            val plan = confirmation.plan
            val shipment = confirmation.shipment
            return ConfirmationResponse(
                confirmation.job.jobType,
                confirmation.job.dueAt,
                confirmation.message,
                plan?.planned.orEmpty().map(PlannedLineResponse::from),
                plan?.skipped.orEmpty().map { ProblemLineResponse(it.orderNo, it.lineNo, it.reason.code, it.reason.message) },
                shipment?.shipped.orEmpty().map(ShippedLineResponse::from),
                shipment?.short.orEmpty().map(ShortLineResponse::from),
                shipment?.failed.orEmpty().map { ProblemLineResponse(it.orderNo, it.lineNo, it.errorCode.code, it.errorCode.message) },
                confirmation.workOrders.map(ConfirmationWorkOrderResponse::from),
            )
        }
    }
}
