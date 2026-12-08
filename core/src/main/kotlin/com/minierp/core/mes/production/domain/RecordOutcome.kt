package com.minierp.core.mes.production.domain

/** 설비가 보낸 사건 하나를 적으려 한 결과. 같은 설비, 같은 순번이 이미 있을 때 내용으로 갈린다. */
enum class RecordOutcome {
    /** 처음 온 것이라 적었다 */
    RECORDED,

    /** 같은 내용이 이미 있어 버렸다(COL-01) */
    DUPLICATE,

    /** 같은 순번에 다른 내용이 있어 적지 않았다(COL-02) */
    CONFLICT,
}
