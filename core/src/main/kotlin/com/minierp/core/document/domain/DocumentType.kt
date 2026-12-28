package com.minierp.core.document.domain

/** 문서의 종류. 값은 스키마의 검사 제약(ck_document_document_type)과 같다. 종류마다 붙는 이름표가 다르다(ck_document_label). */
enum class DocumentType {
    /** 법령. 이름표 없음 */
    LAW,

    /** 설비 관리 기준서. 설비 하나 */
    EQUIPMENT_MANUAL,

    /** 작업표준서. 금형(조립은 받침대) 하나 */
    WORK_STANDARD,

    /** 불량 조치 가이드. 불량 유형 하나 */
    DEFECT_GUIDE,

    /** 사내 절차. 이름표 없음 */
    PROCEDURE,
}
