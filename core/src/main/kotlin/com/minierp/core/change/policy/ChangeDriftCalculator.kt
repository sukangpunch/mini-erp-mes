package com.minierp.core.change.policy

import com.minierp.core.mes.workorder.dto.internal.WorkOrderChangePreviewDto
import com.minierp.core.mes.workorder.dto.internal.WorkOrderPlaceDto
import java.time.Duration
import java.time.LocalDateTime

/**
 * 승인 때 보여 준 미리보기와 실행하려는 지금의 미리보기를 견준다(APV-03).
 * 옮겨 갈 자리와 기다리게 되는 조립만 견준다. 셋업이 생기는 작업지시와 납기 위험은 보여 주기만 하는 영향이다.
 */
object ChangeDriftCalculator {

    /** 달라진 까닭. 같으면 null 이다. */
    fun driftOf(
        approved: WorkOrderChangePreviewDto,
        now: WorkOrderChangePreviewDto,
    ): String? {
        val reasons = buildList {
            if (!samePlace(approved.to, now.to)) add("승인 때와 자리가 다릅니다: ${describe(approved.to)} → ${describe(now.to)}")
            val approvedWaiting = approved.waitingAssemblies.map { it.workOrderNo }
            val nowWaiting = now.waitingAssemblies.map { it.workOrderNo }
            if (approvedWaiting != nowWaiting) add("승인 때와 기다리게 되는 조립이 다릅니다: $approvedWaiting → $nowWaiting")
        }
        return reasons.takeIf { it.isNotEmpty() }?.joinToString(", ")
    }

    // 시작과 끝은 10분 안의 차이를 같다고 본다. 등록과 시계 멈춤 사이에 흐른 몇 초로 실패하지 않게 한다(2026-12-26에 사용자가 정함)
    private fun samePlace(
        approved: WorkOrderPlaceDto,
        now: WorkOrderPlaceDto,
    ): Boolean =
        approved.equipmentId == now.equipmentId &&
            approved.workDate == now.workDate &&
            close(approved.startAt, now.startAt) &&
            close(approved.endAt, now.endAt)

    private fun close(
        approved: LocalDateTime,
        now: LocalDateTime,
    ): Boolean = Duration.between(approved, now).abs() <= TOLERANCE

    private fun describe(place: WorkOrderPlaceDto): String = "${place.equipmentCode} ${place.startAt} ~ ${place.endAt}"

    private val TOLERANCE: Duration = Duration.ofMinutes(10)
}
