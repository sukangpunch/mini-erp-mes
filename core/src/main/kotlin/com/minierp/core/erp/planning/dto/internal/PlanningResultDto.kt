package com.minierp.core.erp.planning.dto.internal

/**
 * 계획을 한 번 실행한 결과. DB 에 저장하지 않고 실행한 쪽에 돌려주기만 한다.
 *
 * @param planned 계획한 수주 줄. 계획한 순서다
 * @param skipped 계획하지 못해 건너뛴 수주 줄. OPEN 으로 남아 있고 다음 실행에서 다시 시도한다
 * @param leftOutCount 납기가 계획 기간 밖이라 손대지 않은 수주 줄의 수
 */
data class PlanningResultDto(
    val planned: List<PlannedLineDto>,
    val skipped: List<SkippedLineDto>,
    val leftOutCount: Long,
)
