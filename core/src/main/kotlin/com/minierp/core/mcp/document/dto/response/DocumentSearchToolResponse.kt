package com.minierp.core.mcp.document.dto.response

import com.minierp.core.document.dto.internal.DocumentSearchHitDto

/** 문서 검색 도구의 답. 질문과 가까운 순서의 조각들이다(DOC-07). 넣은 문서가 없으면 빈 목록이다(DOC-10). */
data class DocumentSearchToolResponse(
    val query: String,
    val results: List<DocumentHitToolResponse>,
) {
    companion object {
        fun of(
            query: String,
            hits: List<DocumentSearchHitDto>,
        ) = DocumentSearchToolResponse(query, hits.map(DocumentHitToolResponse::from))
    }
}
