package com.minierp.core.mes.production.domain

/**
 * 사이클 로그의 공정값 여덟(PTR-04). key 는 에이전트가 고를 때와 답에 쓰는 이름이다.
 * 조립 설비의 사이클에는 사이클 타임만 있다(PTR-05).
 */
enum class ProcessValue(
    val key: String,
) {
    CYCLE_TIME_SEC("cycleTimeSec"),
    BARREL_TEMP("barrelTemp"),
    MOLD_TEMP("moldTemp"),
    HOPPER_TEMP("hopperTemp"),
    INJECTION_PRESSURE("injectionPressure"),
    INJECTION_SPEED("injectionSpeed"),
    FILLING_TIME_SEC("fillingTimeSec"),
    CUSHION("cushion"),
    ;

    companion object {
        fun ofKey(key: String): ProcessValue? = entries.firstOrNull { it.key == key }
    }
}
