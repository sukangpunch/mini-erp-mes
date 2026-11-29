package com.minierp.core.planning.exception

import com.minierp.core.global.exception.ErrorCode
import org.springframework.http.HttpStatus

/** 수주 줄을 계획하지 못한 이유. 계획은 그 줄만 건너뛰고 이 코드를 결과에 담아 알린다. */
enum class PlanningErrorCode(
    override val status: HttpStatus,
    override val code: String,
    override val message: String,
) : ErrorCode {
    // 임시다. 지금은 완제품 재고로 전부 채워지는 줄만 계획한다. 생산오더와 작업지시를 만들게 되면 없앤다 (docs/plan/planning-slice.md 의 3단계)
    PRODUCTION_NOT_SUPPORTED(
        HttpStatus.UNPROCESSABLE_ENTITY,
        "PLANNING_PRODUCTION_NOT_SUPPORTED",
        "재고로 채워지지 않는 수주 줄은 아직 계획하지 못합니다",
    ),

    NO_SLOT_IN_WORK_CALENDAR(HttpStatus.UNPROCESSABLE_ENTITY, "PLANNING_NO_SLOT_IN_WORK_CALENDAR", "근무 달력 안에 작업지시를 넣을 자리가 없습니다"),
}
