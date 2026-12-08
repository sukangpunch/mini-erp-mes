package com.minierp.core.mes.scheduling.policy

import com.minierp.core.mes.scheduling.dto.internal.MoldEquipmentCandidateDto
import java.time.LocalDateTime

/** 금형과 설비를 함께 고른다. 수율이 높은 금형이 빌 때까지 기다리지 않고, 가장 일찍 시작할 수 있는 조합을 쓴다. */
object MoldEquipmentSelector {

    // 일찍 시작하는 것 → 셋업이 없는 것 → 수율이 높은 것 → 사이클이 짧은 것. 끝까지 같으면 코드의 순서라 결과가 흔들리지 않는다
    private val ORDER = compareBy<MoldEquipmentCandidateDto> { it.startAt }
        .thenBy { it.needsSetup }
        .thenByDescending { it.expectedYield }
        .thenBy { it.cycleTimeSec }
        .thenBy { it.moldCode }
        .thenBy { it.equipmentCode }

    /**
     * 조합이 시작할 수 있는 가장 이른 시각. 빈틈에 끼워 넣지 않으므로 설비와 금형의 마지막 작업이 끝난 뒤다.
     *
     * @param planStart 계획한 다음 근무일의 06시. 그보다 앞에는 넣지 않는다
     * @param equipmentFreeAt 그 설비의 마지막 작업이 끝나는 시각. 잡힌 작업이 없으면 null
     * @param moldFreeAt 그 금형의 마지막 작업이 끝나는 시각. 잡힌 작업이 없으면 null
     */
    fun earliestStart(
        planStart: LocalDateTime,
        equipmentFreeAt: LocalDateTime?,
        moldFreeAt: LocalDateTime?,
    ): LocalDateTime = listOfNotNull(planStart, equipmentFreeAt, moldFreeAt).max()

    /** 조합이 하나도 없으면 null 이다. 쓸 수 있는 금형이 없거나 올릴 설비가 없는 경우다. */
    fun select(candidates: List<MoldEquipmentCandidateDto>): MoldEquipmentCandidateDto? = candidates.minWithOrNull(ORDER)
}
