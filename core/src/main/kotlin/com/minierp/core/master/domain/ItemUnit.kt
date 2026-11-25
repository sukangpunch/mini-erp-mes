package com.minierp.core.master.domain

/** 품목을 세는 단위. 값은 스키마의 검사 제약(ck_item_unit)과 같다. */
enum class ItemUnit {
    /** 개수로 센다. 성형품, 완제품, 클립 */
    EA,

    /** 무게로 단다. 수지, 마스터배치 */
    KG,
}
