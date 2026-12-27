package com.minierp.core.mes.collector.exception

import com.minierp.core.global.exception.ErrorCode
import org.springframework.http.HttpStatus

/** 수집기가 메시지를 적지 않고 따로 빼 두는 이유(COL-02, COL-04, COL-09, COL-10). HTTP 로 나가지 않지만 다른 업무의 오류 코드와 모양을 맞춘다. */
enum class CollectorErrorCode(
    override val status: HttpStatus,
    override val code: String,
    override val message: String,
) : ErrorCode {
    UNKNOWN_EQUIPMENT(HttpStatus.NOT_FOUND, "COLLECTOR_UNKNOWN_EQUIPMENT", "DB 에 없는 설비의 메시지입니다"),
    UNKNOWN_WORK_ORDER(HttpStatus.NOT_FOUND, "COLLECTOR_UNKNOWN_WORK_ORDER", "DB 에 없거나 그 설비에 잡히지 않은 작업지시의 메시지입니다"),
    UNKNOWN_MATERIAL(HttpStatus.NOT_FOUND, "COLLECTOR_UNKNOWN_MATERIAL", "DB 에 없거나 원자재가 아닌 품목을 부은 메시지입니다"),

    // 붓지 않은 LOT 를 부은 것으로 보이게 하므로 드러낸다
    NON_POSITIVE_QTY(HttpStatus.UNPROCESSABLE_ENTITY, "COLLECTOR_NON_POSITIVE_QTY", "부은 양이 0 이하인 메시지입니다"),

    // LOT 번호는 자재 코드를 넣어 지으므로 정상이면 생기지 않는다. 기준정보나 시뮬레이터가 어긋난 것이라 드러낸다
    LOT_MATERIAL_MISMATCH(HttpStatus.CONFLICT, "COLLECTOR_LOT_MATERIAL_MISMATCH", "이미 다른 자재의 LOT 번호입니다"),

    // 시뮬레이터가 순번을 처음부터 다시 세면 생긴다. 버리면 기록이 조용히 사라지므로 드러낸다
    SEQ_CONFLICT(HttpStatus.CONFLICT, "COLLECTOR_SEQ_CONFLICT", "같은 순번에 다른 내용이 이미 있습니다"),
}
