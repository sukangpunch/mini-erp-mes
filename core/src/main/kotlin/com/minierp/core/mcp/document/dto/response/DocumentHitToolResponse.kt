package com.minierp.core.mcp.document.dto.response

import com.minierp.core.document.domain.DocumentType
import com.minierp.core.document.dto.internal.DocumentSearchResultDto
import java.math.BigDecimal
import java.time.LocalDate

/**
 * 찾은 조각 하나와 답에 달 출처. distance 는 0 에 가까울수록 질문과 가깝다.
 * sameSectionIn 은 같은 이름의 절이 있어 이 조각에 접힌 문서들이다(DOC-12).
 */
data class DocumentHitToolResponse(
    val documentCode: String,
    val documentType: DocumentType,
    val title: String,
    val sectionLabel: String,
    val content: String,
    val sourceUrl: String,
    val effectiveDate: LocalDate,
    val distance: BigDecimal,
    val sameSectionIn: List<String>,
) {
    companion object {
        fun from(result: DocumentSearchResultDto) = DocumentHitToolResponse(
            documentCode = result.hit.documentCode,
            documentType = result.hit.documentType,
            title = result.hit.title,
            sectionLabel = result.hit.sectionLabel,
            content = result.hit.content,
            sourceUrl = result.hit.sourceUrl,
            effectiveDate = result.hit.effectiveDate,
            distance = result.hit.distance,
            sameSectionIn = result.sameSectionIn,
        )
    }
}
