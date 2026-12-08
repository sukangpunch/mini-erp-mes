package com.minierp.core.mes.sse.domain

/** 공장 화면에 보내는 SSE 이벤트의 종류. 값은 계약(ontology/contracts.md)의 이벤트 이름이다. */
enum class StreamEvent(
    val eventName: String,
) {
    EQUIPMENT_SNAPSHOT("equipment.snapshot"),
    EQUIPMENT_STATUS("equipment.status"),
    EQUIPMENT_PROGRESS("equipment.progress"),

    // 브라우저의 EventSource 는 SSE 주석을 화면 코드에 넘기지 않으므로 빈 신호도 이름 있는 이벤트로 보낸다(SCR-03-2)
    HEARTBEAT("heartbeat"),
}
