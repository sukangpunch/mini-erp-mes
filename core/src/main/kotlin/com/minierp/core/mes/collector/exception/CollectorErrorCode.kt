package com.minierp.core.mes.collector.exception

import com.minierp.core.global.exception.ErrorCode
import org.springframework.http.HttpStatus

/** 수집기가 메시지를 적지 않고 따로 빼 두는 이유(COL-02, COL-04). HTTP 로 나가지 않지만 다른 업무의 오류 코드와 모양을 맞춘다. */
enum class CollectorErrorCode(
    override val status: HttpStatus,
    override val code: String,
    override val message: String,
) : ErrorCode {
    UNKNOWN_EQUIPMENT(HttpStatus.NOT_FOUND, "COLLECTOR_UNKNOWN_EQUIPMENT", "DB 에 없는 설비의 메시지입니다"),
    UNKNOWN_WORK_ORDER(HttpStatus.NOT_FOUND, "COLLECTOR_UNKNOWN_WORK_ORDER", "DB 에 없거나 그 설비에 잡히지 않은 작업지시의 메시지입니다"),

    // 시뮬레이터가 순번을 처음부터 다시 세면 생긴다. 버리면 기록이 조용히 사라지므로 드러낸다
    SEQ_CONFLICT(HttpStatus.CONFLICT, "COLLECTOR_SEQ_CONFLICT", "같은 순번에 다른 내용이 이미 있습니다"),
}
