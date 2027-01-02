package com.minierp.core.mcp.document.dto.response

import com.minierp.core.document.dto.internal.DocumentSearchAnswerDto

/**
 * 문서 검색 도구의 답. 질문과 가까운 순서의 조각들이다(DOC-07). 넣은 문서가 없으면 빈 목록이다(DOC-10).
 * expandedTerms 는 질문의 현장 말 때문에 덧붙여 찾은 문서 말이다(DOC-15).
 */
data class DocumentSearchToolResponse(
    val query: String,
    val expandedTerms: List<String>,
    val results: List<DocumentHitToolResponse>,
) {
    companion object {
        fun of(
            query: String,
            answer: DocumentSearchAnswerDto,
        ) = DocumentSearchToolResponse(query, answer.expandedTerms, answer.results.map(DocumentHitToolResponse::from))
    }
}
