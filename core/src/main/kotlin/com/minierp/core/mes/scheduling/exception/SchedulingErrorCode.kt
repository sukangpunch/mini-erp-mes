package com.minierp.core.mes.scheduling.exception

import com.minierp.core.global.exception.ErrorCode
import org.springframework.http.HttpStatus

/** 일정 계획의 오류 코드. 계획에서 그 수주 줄을 건너뛴 이유로만 쓰이고 API 로 나가지 않는다. */
enum class SchedulingErrorCode(
    override val status: HttpStatus,
    override val code: String,
    override val message: String,
) : ErrorCode {
    // 그 품목의 금형(조립이면 받침대)이 없거나 모두 정비 중이다
    NO_USABLE_MOLD(HttpStatus.UNPROCESSABLE_ENTITY, "SCHEDULING_NO_USABLE_MOLD", "쓸 수 있는 금형이 없습니다"),
    NO_EQUIPMENT_FOR_MOLD(HttpStatus.UNPROCESSABLE_ENTITY, "SCHEDULING_NO_EQUIPMENT_FOR_MOLD", "금형을 올릴 수 있는 설비가 없습니다"),
    NO_SLOT_IN_WORK_CALENDAR(HttpStatus.UNPROCESSABLE_ENTITY, "SCHEDULING_NO_SLOT_IN_WORK_CALENDAR", "근무 달력 안에 작업지시를 넣을 자리가 없습니다"),
}
