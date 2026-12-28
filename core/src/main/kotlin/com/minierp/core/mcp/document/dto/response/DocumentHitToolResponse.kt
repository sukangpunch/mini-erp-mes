package com.minierp.core.mcp.document.dto.response

import com.minierp.core.document.domain.DocumentType
import com.minierp.core.document.dto.internal.DocumentSearchHitDto
import java.math.BigDecimal
import java.time.LocalDate

/** 찾은 조각 하나와 답에 달 출처. distance 는 0 에 가까울수록 질문과 가깝다. */
data class DocumentHitToolResponse(
    val documentCode: String,
    val documentType: DocumentType,
    val title: String,
    val sectionLabel: String,
    val content: String,
    val sourceUrl: String,
    val effectiveDate: LocalDate,
    val distance: BigDecimal,
) {
    companion object {
        fun from(hit: DocumentSearchHitDto) = DocumentHitToolResponse(
            documentCode = hit.documentCode,
            documentType = hit.documentType,
            title = hit.title,
            sectionLabel = hit.sectionLabel,
            content = hit.content,
            sourceUrl = hit.sourceUrl,
            effectiveDate = hit.effectiveDate,
            distance = hit.distance,
        )
    }
}
