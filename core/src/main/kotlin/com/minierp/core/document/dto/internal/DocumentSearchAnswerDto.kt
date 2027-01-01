package com.minierp.core.document.dto.internal

/** 검색의 답. expandedTerms 는 질문의 현장 말 때문에 덧붙여 찾은 문서 말이다(DOC-15). results 는 접은 뒤 가까운 순서다(DOC-12). */
data class DocumentSearchAnswerDto(
    val expandedTerms: List<String>,
    val results: List<DocumentSearchResultDto>,
)
