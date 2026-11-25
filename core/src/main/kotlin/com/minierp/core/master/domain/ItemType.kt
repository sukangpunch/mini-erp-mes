package com.minierp.core.master.domain

/** 품목의 종류. 값은 스키마의 검사 제약(ck_item_item_type)과 같다. */
enum class ItemType {
    /** 원자재: 수지, 마스터배치, 클립. 사 오는 것 */
    RAW,

    /** 반제품: 사출로 찍어 낸 성형품 */
    SEMI,

    /** 완제품: 조립까지 끝난 것. 고객에게 파는 것은 이것뿐이다 */
    FINISHED,
}
