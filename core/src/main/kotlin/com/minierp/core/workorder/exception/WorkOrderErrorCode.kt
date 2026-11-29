package com.minierp.core.workorder.exception

import com.minierp.core.global.exception.ErrorCode
import org.springframework.http.HttpStatus

/** 작업지시를 만들 수 없는 이유. DB 제약으로 막지 못하는 규칙이라 프로그램이 검사한다. */
enum class WorkOrderErrorCode(
    override val status: HttpStatus,
    override val code: String,
    override val message: String,
) : ErrorCode {
    MOLD_NOT_FOR_ITEM(HttpStatus.UNPROCESSABLE_ENTITY, "WORK_ORDER_MOLD_NOT_FOR_ITEM", "그 생산오더의 품목을 만드는 금형이 아닙니다"),

    // 금형 하나는 한 번에 한 설비에만 있을 수 있다
    MOLD_BOOKED_ON_OTHER_EQUIPMENT(
        HttpStatus.CONFLICT,
        "WORK_ORDER_MOLD_BOOKED_ON_OTHER_EQUIPMENT",
        "금형이 같은 시간에 다른 설비에 잡혀 있습니다",
    ),
}
