package com.minierp.core.erp.planning.exception

import com.minierp.core.global.exception.ErrorCode
import org.springframework.http.HttpStatus

/** 계획의 오류 코드. 수주 줄을 계획하지 못한 이유는 그 줄만 건너뛰고 결과에 담아 알린다. */
enum class PlanningErrorCode(
    override val status: HttpStatus,
    override val code: String,
    override val message: String,
) : ErrorCode {
    PRODUCTION_ORDER_NOT_FOUND(HttpStatus.NOT_FOUND, "PRODUCTION_ORDER_NOT_FOUND", "생산오더를 찾을 수 없습니다"),

    // 계획은 한 번에 하나만 돈다. 뒤에 온 것은 기다리지 않고 물러난다
    ALREADY_RUNNING(HttpStatus.CONFLICT, "PLANNING_ALREADY_RUNNING", "계획이 이미 실행 중입니다"),

    // 그 품목의 금형(조립이면 받침대)이 없거나 모두 정비 중이다
    NO_USABLE_MOLD(HttpStatus.UNPROCESSABLE_ENTITY, "PLANNING_NO_USABLE_MOLD", "쓸 수 있는 금형이 없습니다"),
    NO_EQUIPMENT_FOR_MOLD(HttpStatus.UNPROCESSABLE_ENTITY, "PLANNING_NO_EQUIPMENT_FOR_MOLD", "금형을 올릴 수 있는 설비가 없습니다"),

    // 완제품 하나에 성형품 하나가 들어간다고 본다. 없거나 여럿이면 계획하지 못한다
    NO_SINGLE_SEMI_IN_BOM(HttpStatus.UNPROCESSABLE_ENTITY, "PLANNING_NO_SINGLE_SEMI_IN_BOM", "완제품의 BOM에 성형품이 하나가 아닙니다"),
    NO_SLOT_IN_WORK_CALENDAR(HttpStatus.UNPROCESSABLE_ENTITY, "PLANNING_NO_SLOT_IN_WORK_CALENDAR", "근무 달력 안에 작업지시를 넣을 자리가 없습니다"),
}
