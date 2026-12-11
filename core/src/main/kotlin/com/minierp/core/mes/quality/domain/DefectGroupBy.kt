package com.minierp.core.mes.quality.domain

/** 불량 요약을 묶는 기준(DEF-02). 매퍼는 이 값으로 묶는 칸을 고른다. */
enum class DefectGroupBy {
    LINE,
    EQUIPMENT,
    ITEM,
    DEFECT_TYPE,
}
